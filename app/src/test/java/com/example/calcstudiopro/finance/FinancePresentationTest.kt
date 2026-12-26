package com.example.calcstudiopro.finance

import com.example.calcstudiopro.navigation.activeModeRoute
import com.example.calcstudiopro.navigation.availableModes
import org.junit.Assert.*
import org.junit.Test

class FinancePresentationTest {
    @Test fun modesAreOrderedAndSecondaryRoutesBelongToTheirModes() {
        assertEquals(
            listOf("calculator", "history", "converter", "statistics", "geometry", "arithmetic", "functions", "finance", "complexes"),
            availableModes.map { it.route }
        )
        assertEquals(
            listOf("Calculatrice", "Historique", "Convertisseur", "Statistiques", "Géométrie", "Arithmétique", "Fonctions", "Finances", "Complexes"),
            availableModes.map { it.label }
        )
        assertTrue(availableModes.all { it.enabled })
        assertEquals(listOf("interest", "loans", "savings", "return", "inflation", "commerce"), FinanceFamily.entries.map { it.id })
        listOf("finance", "finance/settings", "finance/history/{entryId}", "finance/tool/{toolId}", "finance/family/{familyId}")
            .forEach { assertEquals("finance", activeModeRoute(it)) }
        assertEquals("functions", activeModeRoute("functions/edit/{slotId}"))
        assertEquals("statistics", activeModeRoute("statistics-graphs"))
    }

    @Test fun csvEscapesTextAndPreservesExactNumericValues() {
        val table = FinanceTable(
            listOf(FinanceColumn("Libellé"), FinanceColumn("Capital", FinanceUnit.AMOUNT), FinanceColumn("Taux", FinanceUnit.PERCENT)),
            listOf(
                listOf(FinanceCell.Label("A;\"B\"\nC"), FinanceCell.Number("-12.123456".toBigDecimal()), FinanceCell.Empty),
                listOf(FinanceCell.Label("D"), FinanceCell.Empty, FinanceCell.Number("0.0012345".toBigDecimal()))
            )
        )
        assertEquals(
            "Libellé;Capital (€);Taux (%)\r\n\"A;\"\"B\"\"\nC\";-12,123456;\r\nD;;0,0012345\r\n",
            buildString { table.writeCsv(this, FinanceSettings()) }
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun aTableRejectsMisalignedRows() {
        FinanceTable(listOf(FinanceColumn("Montant")), listOf(emptyList()))
    }
}
