package co.epitre.aelf_lectures.notes

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DictatedTextTest {
    private fun check(expected: String, dictated: String) = assertEquals(expected, DictatedText.clean(dictated))

    @Test
    fun testPlainTextIsUntouched() {
        check("Jésus a eu compassion de la foule", "Jésus a eu compassion de la foule")
        check("C'est un bon point pour moi.", "C'est un bon point pour moi.")
        check("il est arrivé à ce point", " il est arrivé à ce point ")
    }

    @Test
    fun testNewLines() {
        check("Première idée.\nDeuxième idée", "Première idée point à la ligne deuxième idée")
        check("Première idée\nDeuxième idée", "Première idée à la ligne deuxième idée")
        check("Première idée.\nDeuxième idée", "Première idée. Nouveau paragraphe. Deuxième idée")
        check("\n", "à la ligne")
    }

    @Test
    fun testPunctuation() {
        check("Pourquoi sept pains\u202F? Je ne sais pas", "Pourquoi sept pains point d'interrogation je ne sais pas")
        check("Merci\u202F!", "Merci point d’exclamation")
        check("Du pain, des poissons", "Du pain virgule des poissons")
        check("3 virgule 5 kilos", "3 virgule 5 kilos")
        check("Il dit «\u202FEffata\u202F»", "Il dit ouvrez les guillemets Effata fermez les guillemets")
    }
}
