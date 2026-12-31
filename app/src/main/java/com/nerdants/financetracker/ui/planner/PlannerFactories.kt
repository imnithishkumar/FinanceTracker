// app/src/main/java/com/nerdants/financetracker/ui/planner/PlannerFactories.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nerdants.financetracker.data.model.DebtType
import com.nerdants.financetracker.data.model.DebtUi
import com.nerdants.financetracker.domain.finance.DebtLite
import com.nerdants.financetracker.ui.main.MainViewModel
import kotlinx.coroutines.flow.map
import java.time.ZoneId

fun DebtUi.toLite(): DebtLite = DebtLite(
    id = debt.id, counterparty = debt.counterparty, owe = type == DebtType.BORROWED, remaining = remaining,
    due = debt.dueDate.toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
)

fun plannerViewModelFactory(main: MainViewModel): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        PlannerViewModel(
            app = this[APPLICATION_KEY] as Application,
            debts = main.debtItems.map { list -> list.filter { it.remaining > 0.005 }.map { it.toLite() } }
        )
    }
}

fun importViewModelFactory(main: MainViewModel): ViewModelProvider.Factory = viewModelFactory {
    initializer { ImportViewModel(this[APPLICATION_KEY] as Application, main.rows) }
}
