package com.example.calcstudiopro.finance.ui

import androidx.compose.ui.text.AnnotatedString
import com.example.calcstudiopro.finance.FinanceExample
import com.example.calcstudiopro.finance.FinanceUnit
import com.example.calcstudiopro.finance.interest.Frequency
import com.example.calcstudiopro.finance.interest.InterestOptions
import com.example.calcstudiopro.finance.interest.interestInputs
import com.example.calcstudiopro.finance.interest.interestTool
import com.example.calcstudiopro.finance.ui.FinanceEducationBlock.Example
import com.example.calcstudiopro.finance.ui.FinanceEducationBlock.Formula
import com.example.calcstudiopro.finance.ui.FinanceEducationBlock.Paragraph

internal fun interestEducation(options: InterestOptions): Map<FinanceEducationTopic, List<FinanceEducationBlock>> {
    val simple = options.simple
    val continuous = !simple && options.frequency == Frequency.CONTINUOUS
    val definition = when {
        simple -> "Les intérêts sont calculés sur le capital de départ. Ils s’ajoutent au montant final sans produire eux-mêmes de nouveaux intérêts."
        continuous -> "La capitalisation continue est la limite d’une capitalisation périodique dont la fréquence augmente à taux nominal fixé. La limite fait apparaître le nombre e."
        else -> "À chaque période complète, les intérêts rejoignent le capital et produisent eux-mêmes des intérêts pendant les périodes suivantes."
    }
    val variables = "C₀ est le capital initial, Cᶠ le capital final et t la durée en années. I = Cᶠ − C₀. Les taux des formules sont en décimal : 5 % vaut 0,05."
    val direct = when {
        simple -> "G = 1 + r × t        Cᶠ = C₀ × G        I = C₀ × r × t"
        continuous -> "G = exp(δ × t)        Cᶠ = C₀ × G        i = exp(δ) − 1"
        else -> "G = (1 + j/m)^(m × t)        Cᶠ = C₀ × G"
    }
    val inverse = when {
        simple -> "C₀ = Cᶠ/G       r = (Cᶠ/C₀ − 1)/t       t = (Cᶠ/C₀ − 1)/r"
        continuous -> "C₀ = Cᶠ/G       δ = ln(Cᶠ/C₀)/t       t = ln(Cᶠ/C₀)/δ"
        else -> "C₀ = Cᶠ/G       j = m × ((Cᶠ/C₀)^(1/(m × t)) − 1)       t = ln(Cᶠ/C₀)/(m × ln(1 + j/m))"
    }
    val exampleOptions = InterestOptions(simple = simple, frequency = if (continuous) Frequency.CONTINUOUS else Frequency.ANNUAL)
    val contextExample = when {
        simple -> "Avec 10 000 à 5 % sur 10 ans, chaque année ajoute 500. On obtient 5 000 d’intérêts et un capital final de 15 000."
        continuous -> "Avec 10 000 à 5 % continu sur un an, on multiplie par e^0,05. Le capital final vaut environ 10 512,71."
        else -> "Avec 10 000 à 5 % nominal sur 10 ans et une capitalisation annuelle, on multiplie le capital par 1,05 dix fois. Le capital final vaut environ 16 288,95."
    }
    fun example(option: InterestOptions, years: String) = Example(FinanceExample(
        interestTool.id, interestInputs(option.copy(duration = FinanceUnit.YEARS), "10000", "5", years)
    ))
    val other = if (simple) "Exemple comparatif · charger les intérêts composés annuels."
    else "Exemple comparatif · charger les intérêts simples."
    return mapOf(
        FinanceEducationTopic.DEFINITION to listOf(Paragraph(definition)),
        FinanceEducationTopic.FORMULAS to buildList {
            add(Formula(AnnotatedString(direct), variables))
            add(Formula(AnnotatedString(inverse), "Ces inverses s’appliquent lorsque le dénominateur est non nul et que la solution appartient au domaine."))
            if (!simple) {
                add(Paragraph("Le taux nominal périodique j se répartit sur m périodes : le taux par période est j/m. Le taux effectif annuel i vaut (1 + j/m)^m − 1. Inversement, j = m × ((1 + i)^(1/m) − 1)."))
                add(Paragraph("En continu, δ est la force d’intérêt et δ = ln(1 + i). Le nombre e apparaît parce que (1 + δ/m)^m tend vers exp(δ) quand m augmente."))
                add(Paragraph("Avec le prorata simple, m × t se décompose en n périodes entières et une fraction f. Le facteur vaut (1 + j/m)^n × (1 + f × j/m). Pour retrouver la durée, on inverse le prorata après avoir identifié la dernière période entière."))
            }
        },
        FinanceEducationTopic.EXAMPLE to buildList {
            add(Paragraph(contextExample))
            add(example(exampleOptions, if (continuous) "1" else "10"))
            if (!simple && !continuous) {
                add(Paragraph("Sur 2,5 ans à 5 % nominal annuel, la convention exponentielle donne environ 11 297,26. Le prorata appliqué à la demi-période donne 11 300,63."))
                add(example(exampleOptions.copy(prorata = true), "2.5"))
            }
        },
        FinanceEducationTopic.INTERPRETATION to listOf(
            Paragraph("Comparaison sur 20 ans à partir de 10 000 et au taux annuel de 5 %. Les intérêts simples produisent un capital final de 20 000. Avec une capitalisation annuelle, le capital final atteint environ 26 532,98. Les intérêts des premières années expliquent l’écart puisqu’ils entrent eux aussi dans la base du calcul composé."),
            Paragraph(other),
            example(InterestOptions(simple = !simple), "20")
        ),
        FinanceEducationTopic.LIMITS to listOf(
            Paragraph(if (simple) "À taux positif, le capital croît linéairement. Un taux négatif le fait décroître jusqu’à zéro. Au-delà, le facteur devient négatif et le modèle sort de son domaine."
            else "Les intérêts composés croissent de façon exponentielle sous la convention exponentielle. Avec le prorata simple, la croissance est linéaire entre deux capitalisations. Un taux admissible négatif réduit le capital, qui reste strictement positif si le capital initial est positif."),
            Paragraph("Le taux est constant et les modèles supposent l’absence de versements et de retraits. À durée nulle, aucun intérêt n’est acquis. Si le capital initial est nul, le rendement global est indéfini.")
        ),
        FinanceEducationTopic.FACT to listOf(
            Paragraph("La règle des 72 estime le temps de doublement en divisant 72 par le taux effectif annuel en pourcentage. Elle est surtout utile pour des taux positifs modérés. La durée exacte avec la convention exponentielle est ln(2) / ln(1 + i)."),
            Paragraph("La convention de 360 ou 365 jours fixe la fraction d’année que représente une durée en jours. Elle détermine aussi le nombre de périodes en capitalisation quotidienne. À taux nominal positif fixé, une fréquence plus élevée augmente le taux effectif annuel.")
        )
    )
}
