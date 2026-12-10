package com.example.calcstudiopro.finance

import com.example.calcstudiopro.finance.interest.FINAL
import com.example.calcstudiopro.finance.interest.InterestOptions
import com.example.calcstudiopro.finance.interest.RATE
import com.example.calcstudiopro.finance.interest.TIME
import com.example.calcstudiopro.finance.interest.changeInterestOptions
import com.example.calcstudiopro.finance.interest.interestInputs
import com.example.calcstudiopro.finance.interest.interestTool
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class FinanceDisplayPolishTest {
    @Test fun monetaryDurationAndRatePresentationHasIndependentPrecision() {
        val settings = FinanceSettings()
        fun formatted(number: String, unit: FinanceUnit) =
            formatFinanceValue(FinanceValue(number.toBigDecimal(), unit), settings)
        assertEquals("10\u202F333,33 €", formatted("10333.33333333", FinanceUnit.AMOUNT))
        assertEquals("-12,35 €", formatted("-12.3456", FinanceUnit.AMOUNT))
        assertEquals("10 ans", formatted("10", FinanceUnit.YEARS))
        assertEquals("2,5 mois", formatted("2.500001", FinanceUnit.MONTHS))
        assertEquals("0,61 an", formatted("0.606060606060606", FinanceUnit.YEARS))
        assertEquals("1,23 jour", formatted("1.234567890", FinanceUnit.DAYS))
        assertEquals("5,5000 %", formatted("5.5", FinanceUnit.NOMINAL_RATE))
        assertEquals("-40,1263 %", formatted("-40.126304", FinanceUnit.EFFECTIVE_RATE))
        assertEquals("≈ -0,00 €", formatted("-0.00001", FinanceUnit.AMOUNT))
        assertEquals("0,00 €", formatted("0", FinanceUnit.AMOUNT))
        assertEquals("≈ 0 an", formatted("0.00001", FinanceUnit.YEARS))
        assertEquals("1,23E1001 €", formatted("1.234E1001", FinanceUnit.AMOUNT))
        assertEquals("12,3 €", formatFinanceValue(FinanceValue("12.34".toBigDecimal(), FinanceUnit.AMOUNT), settings.copy(amountDecimals = 1)))
        assertNull(parseFinanceDraft("1,"))
        assertEquals("-1234.56".toBigDecimal(), parseFinanceDraft("−1\u202F234,56"))
    }

    @Test fun formattingInversesAndChangingUnitsPreserveCanonicalDraftUntilAnActualEdit() {
        val sessions = FinanceSessions()
        val options = InterestOptions(simple = true)
        sessions.load(interestTool, interestInputs(options, "10000", "5.5", "0.606060606060606060606060606060606"))
        sessions.selectUnknown(interestTool, TIME)
        val preciseCapital = sessions.validatedCalculation(interestTool)!!.inputs.values.getValue(FINAL)
        assertTrue(preciseCapital.number.scale() > 2)
        assertEquals("10\u202F333,33 €", formatFinanceValue(preciseCapital, FinanceSettings()))
        sessions.selectUnknown(interestTool, RATE)
        val before = sessions.validatedCalculation(interestTool)!!.inputs.values.getValue(TIME).number
        changeInterestOptions(sessions, options.copy(duration = FinanceUnit.MONTHS))
        val months = sessions.validatedCalculation(interestTool)!!.inputs.values.getValue(TIME).number
        assertTrue((months - before * "12".toBigDecimal()).abs() < "1e-30".toBigDecimal())
        assertEquals(preciseCapital, sessions.validatedCalculation(interestTool)!!.inputs.values.getValue(FINAL))
        sessions.edit(interestTool, FINAL, "10\u202F333,33")
        assertEquals("10333.33".toBigDecimal(), sessions.validatedCalculation(interestTool)!!.inputs.values.getValue(FINAL).number)
    }

    @Test fun csvLocalTimestampAndContents() {
        val local = LocalDateTime.of(2026, 12, 6, 18, 38, 24)
        assertEquals("CalcStudioPro_InteretsSimples_2026-12-06_18-38-24.csv",
            financeCsvName(InterestOptions(simple = true).csvNature, local))
        assertEquals("CalcStudioPro_InteretsComposes_2026-12-06_18-38-24.csv",
            financeCsvName(InterestOptions().csvNature, local))
        val table = FinanceTable(
            listOf(FinanceColumn("Capital", FinanceUnit.AMOUNT)),
            listOf(listOf(FinanceCell.Number("10333.333333333333333".toBigDecimal())))
        )
        val csv = buildString { table.writeCsv(this, FinanceSettings()) }
        assertEquals("Capital (€)\r\n10333,333333333333333\r\n", csv)
    }
}
