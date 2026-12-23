package com.example.platform.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.BirrLedgerApp
import com.example.domain.ledger.BalanceCalculator
import com.example.domain.ledger.BudgetCalculator
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.money.MoneyMath
import com.example.domain.schedule.RecurrenceCalculator
import com.example.data.repository.LedgerRepository.Companion.toRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    val app = context.applicationContext as? BirrLedgerApp ?: return
    val appContext = context.applicationContext
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        withTimeoutOrNull(8_500L) {
          val settings = app.container.settingsDataStore.settings.first()
        when (action) {
          ReminderScheduler.ACTION_DAILY_CASH_REMINDER -> {
            if (settings.dailyCashReminderEnabled) {
              NotificationHelper.showReminderNotification(
                context = appContext,
                notificationId = NotificationHelper.NOTIFICATION_ID_DAILY_CASH,
                title = "Log today's cash spending",
                content = "Tap to quickly record any cash purchases you made today.",
                targetTabExtra = NotificationHelper.TARGET_QUICK_ADD,
              )
              ReminderScheduler.scheduleDaily(
                context = appContext,
                action = ReminderScheduler.ACTION_DAILY_CASH_REMINDER,
                requestCode = 3101,
                hour = settings.dailyReminderHour,
                minute = settings.dailyReminderMinute,
                forceTomorrow = true,
              )
            }
          }

          ReminderScheduler.ACTION_DUE_DATES_CHECK -> {
            val today = RecurrenceCalculator.todayIso()
            val leadDays = settings.reminderLeadDays
            val plansDao = app.container.database.plansDao()

            if (settings.billsEqubRemindersEnabled) {
              val bills = plansDao.observeActiveBills().first()
              val equbs = plansDao.observeActiveEqubs().first()
              val equbPayments = plansDao.observeAllEqubPayments().first()

              val dueLines = buildList {
                bills.forEach { bill ->
                  val delta = RecurrenceCalculator.daysUntil(bill.nextDueDate, today)
                  if (delta != null && delta <= leadDays) {
                    add("${bill.name} (${RecurrenceCalculator.formatRelativeDue(bill.nextDueDate, today)})")
                  }
                }
                equbs.forEach { equb ->
                  val paidRounds =
                    equbPayments
                      .filter { it.equbId == equb.id && it.kind == EqubPaymentKind.CONTRIBUTION }
                      .map { it.roundNumber }
                      .toSet()
                  val nextRound = (1..equb.members).firstOrNull { it !in paidRounds }
                  if (nextRound != null) {
                    val dueIso = RecurrenceCalculator.roundDueDate(equb.startDate, equb.frequency, nextRound)
                    val delta = RecurrenceCalculator.daysUntil(dueIso, today)
                    if (delta != null && delta <= leadDays) {
                      add("${equb.name} R$nextRound (${RecurrenceCalculator.formatRelativeDue(dueIso, today)})")
                    }
                  }
                }
              }

              if (dueLines.isNotEmpty()) {
                val summary = dueLines.take(3).joinToString(" · ")
                val extra = if (dueLines.size > 3) " +${dueLines.size - 3} more" else ""
                NotificationHelper.showReminderNotification(
                  context = context,
                  notificationId = NotificationHelper.NOTIFICATION_ID_BILLS_EQUB,
                  title = "${dueLines.size} upcoming bill/Equb due",
                  content = "$summary$extra",
                  targetTabExtra = NotificationHelper.TARGET_PLANS,
                )
              }
            }

            if (settings.debtRemindersEnabled) {
              val openDebts = plansDao.observeDebts().first().filter { it.status == DebtStatus.OPEN && !it.dueDate.isNullOrBlank() }
              val dueDebts =
                openDebts.mapNotNull { debt ->
                  val due = debt.dueDate ?: return@mapNotNull null
                  val delta = RecurrenceCalculator.daysUntil(due, today)
                  if (delta != null && delta <= leadDays) {
                    "${debt.person} (${RecurrenceCalculator.formatRelativeDue(due, today)})"
                  } else null
                }
              if (dueDebts.isNotEmpty()) {
                NotificationHelper.showReminderNotification(
                  context = context,
                  notificationId = NotificationHelper.NOTIFICATION_ID_DEBTS,
                  title = "${dueDebts.size} debt due date(s)",
                  content = dueDebts.take(3).joinToString(" · "),
                  targetTabExtra = NotificationHelper.TARGET_PLANS,
                )
              }
            }

            if (settings.budgetAlertsEnabled) {
              val now = System.currentTimeMillis()
              val period = BudgetCalculator.currentPeriod(now, settings.paydayStartDay)
              val periodTxs =
                app.container.database.transactionDao()
                  .getInRangeOnce(period.startMillis, period.endMillisExclusive)
                  .map { it.toRecord() }
              val summary = BalanceCalculator.summarizePeriod(periodTxs)
              val feesCatId = app.container.database.categoryDao().getFeesCategory()?.id
              val spendingByCat = BalanceCalculator.spendingByCategory(periodTxs, feesCatId)
              val budgets = plansDao.observeBudgets().first()
              val catsById = app.container.database.categoryDao().observeAll().first().associate { it.id to it.name }

              val overall = budgets.firstOrNull { it.categoryId == null }
              val alerts =
                BudgetAlertEvaluator.evaluate(
                  periodKey = period.rangeLabel,
                  overallSpent = summary.spending,
                  overallLimit = overall?.limitAmount,
                  categoryBudgets = budgets.filter { it.categoryId != null },
                  spendingByCategory = spendingByCat,
                  categoryNames = catsById,
                  alreadyAlertedKeys = settings.lastBudgetAlertKeys,
                )
              if (alerts.isNotEmpty()) {
                val posted =
                  NotificationHelper.showReminderNotification(
                    context = context,
                    notificationId = NotificationHelper.NOTIFICATION_ID_BUDGET,
                    title = "Budget warning",
                    content = alerts.joinToString("\n") { it.message },
                    targetTabExtra = NotificationHelper.TARGET_BUDGET,
                  )
                if (posted) {
                  app.container.settingsDataStore.recordBudgetAlertKeys(
                    newKeys = alerts.map { it.key }.toSet(),
                    periodPrefix = "${period.rangeLabel}:",
                  )
                }
              }
            }

            val needsMorningCheck =
              settings.billsEqubRemindersEnabled || settings.debtRemindersEnabled || settings.budgetAlertsEnabled
            if (needsMorningCheck) {
              ReminderScheduler.scheduleDaily(
                context = appContext,
                action = ReminderScheduler.ACTION_DUE_DATES_CHECK,
                requestCode = 3102,
                hour = ReminderScheduler.DUE_CHECK_HOUR,
                minute = ReminderScheduler.DUE_CHECK_MINUTE,
                forceTomorrow = true,
              )
            }
          }
        }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
