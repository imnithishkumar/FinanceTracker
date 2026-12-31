// app/src/main/java/com/nerdants/financetracker/ui/contacts/DebtMapper.kt   (NEW)
package com.nerdants.financetracker.ui.contacts

import com.google.firebase.Timestamp
import com.nerdants.financetracker.data.model.DebtStatus
import com.nerdants.financetracker.data.model.DebtType
import com.nerdants.financetracker.data.model.DebtUi
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactPayment
import com.nerdants.financetracker.domain.model.Direction
import java.time.LocalDate
import java.time.ZoneId

private fun Timestamp.toLocalDate(): LocalDate = toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

fun DebtUi.toContactDebt() = ContactDebt(
    debtId = debt.id,
    contactId = debt.contactId,
    direction = if (type == DebtType.LENT) Direction.LENT else Direction.BORROWED,
    amount = debt.amount,
    paid = paid,
    settled = status == DebtStatus.SETTLED,
    overdue = status == DebtStatus.OVERDUE,
    date = debt.date.toLocalDate(),
    dueDate = debt.dueDate.toLocalDate(),
    note = debt.note,
    payments = payments.map { ContactPayment(it.id, it.amount, it.date.toLocalDate(), it.note) }
)
