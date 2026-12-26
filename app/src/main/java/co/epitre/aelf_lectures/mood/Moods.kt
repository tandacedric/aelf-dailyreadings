package co.epitre.aelf_lectures.mood

/** A few verses. The numbers are the ones of the liturgical Bible, including for the psalms. */
data class Passage(val book: String, val chapter: String, val first: Int, val last: Int) {
    /** Ex: "Mt 11, 28-30" */
    val reference: String get() = "$book $chapter, " + if (first == last) "$first" else "$first-$last"
    val uri: String
        get() = "https://www.aelf.org/bible/$book/$chapter?reference=$chapter,$first" + if (first == last) "" else "-$last"
}

/**
 * What the reader is going through, and the words of the Bible that may join them there. The texts
 * themselves come from the Bible of the application.
 */
enum class Mood(
    val id: String,
    /** Completes "Je me sens…" or "Je vis…" */
    val label: String,
    val title: String,
    val message: String,
    /** Also suggest talking to someone */
    val suggestsHelp: Boolean,
    val passages: List<Passage>
) {
    ANXIOUS(
        "inquiet", "Inquiet, inquiète", "Quand l’inquiétude prend toute la place",
        "Respire. Tu n’as pas à tout porter en même temps. Voici quelques mots à lire lentement, un seul suffit.",
        true,
        listOf(Passage("Ph", "4", 6, 7), Passage("Mt", "6", 31, 34), Passage("1P", "5", 7, 7), Passage("Ps", "93", 18, 19), Passage("Jn", "14", 27, 27))
    ),
    SAD(
        "triste", "Triste", "Quand le cœur est lourd",
        "Ta tristesse a le droit d’être là. Ces paroles ne l’effacent pas, elles te tiennent compagnie.",
        true,
        listOf(Passage("Ps", "33", 18, 20), Passage("Mt", "5", 4, 4), Passage("Ps", "41", 6, 6), Passage("Is", "61", 1, 1), Passage("Ap", "21", 3, 4))
    ),
    LONELY(
        "seul", "Seul, seule", "Quand on se sent seul",
        "Quelqu’un pense à toi. Et si tu écrivais aussi à une personne que tu aimes, juste pour prendre des nouvelles ?",
        true,
        listOf(Passage("Is", "41", 10, 10), Passage("Ps", "138", 7, 12), Passage("Is", "49", 15, 16), Passage("Ps", "26", 10, 10), Passage("Mt", "28", 20, 20))
    ),
    TIRED(
        "fatigue", "Fatigué, fatiguée", "Quand il n’y a plus de force",
        "Le prophète Élie aussi s’est effondré de fatigue. Dieu ne lui a rien reproché : du pain, de l’eau et du sommeil. Prends soin de toi.",
        true,
        listOf(Passage("Mt", "11", 28, 30), Passage("1R", "19", 5, 8), Passage("Is", "40", 29, 31), Passage("Ps", "22", 1, 3), Passage("2Co", "12", 9, 10))
    ),
    AFRAID(
        "peur", "J’ai peur", "Quand la peur est là",
        "Avoir peur n’est pas manquer de foi. Les disciples aussi ont eu peur dans la tempête.",
        true,
        listOf(Passage("Ps", "26", 1, 1), Passage("Mc", "4", 37, 40), Passage("Is", "43", 1, 2), Passage("Jos", "1", 9, 9), Passage("2Tm", "1", 7, 7))
    ),
    GRIEVING(
        "deuil", "En deuil", "Quand quelqu’un nous manque",
        "Il n’y a pas de bonne façon de pleurer quelqu’un, ni de durée à respecter. Jésus aussi a pleuré son ami.",
        true,
        listOf(Passage("Jn", "11", 33, 36), Passage("Jn", "14", 1, 3), Passage("Rm", "8", 38, 39), Passage("Sg", "3", 1, 3), Passage("1Th", "4", 13, 14))
    ),
    SICK(
        "malade", "Malade", "Quand le corps fait souffrir",
        "Que ces mots t’accompagnent, toi et ceux qui te soignent. Une ligne à la fois, à ton rythme.",
        true,
        listOf(Passage("Ps", "40", 4, 4), Passage("Mc", "5", 25, 34), Passage("Ps", "29", 3, 6), Passage("2Co", "4", 16, 18), Passage("Ps", "22", 4, 4))
    ),
    ANGRY(
        "colere", "En colère", "Quand la colère déborde",
        "Attends un peu avant de répondre. Ces paroles aident à laisser passer la vague.",
        false,
        listOf(Passage("Ps", "36", 7, 8), Passage("Ep", "4", 26, 27), Passage("Jc", "1", 19, 20), Passage("Pr", "15", 1, 1), Passage("Rm", "12", 17, 18))
    ),
    SORRY(
        "pardon", "Besoin de pardon", "Quand on s’en veut",
        "Tu vaux plus que ce que tu regrettes. Le Père guette ton retour, il n’attend pas des comptes.",
        false,
        listOf(Passage("Lc", "15", 20, 24), Passage("Ps", "102", 8, 12), Passage("Jn", "8", 10, 11), Passage("Ps", "50", 3, 4), Passage("1Jn", "1", 8, 9))
    ),
    LOST(
        "perdu", "Je ne sais plus", "Quand le chemin n’est pas clair",
        "Il n’est pas nécessaire de voir toute la route. La prochaine marche suffit.",
        false,
        listOf(Passage("Ps", "118", 105, 105), Passage("Pr", "3", 5, 6), Passage("Ps", "24", 4, 5), Passage("Jr", "29", 11, 13), Passage("Jn", "14", 5, 6))
    ),
    HOPEFUL(
        "espoir", "Besoin d’espoir", "Quand on attend l’aurore",
        "La nuit n’a pas le dernier mot. Voici des paroles écrites par des gens qui l’avaient traversée.",
        false,
        listOf(Passage("Lm", "3", 21, 26), Passage("Rm", "15", 13, 13), Passage("Is", "43", 18, 19), Passage("Rm", "8", 18, 18), Passage("He", "11", 1, 1))
    ),
    GRATEFUL(
        "merci", "Envie de dire merci", "Quand le cœur déborde de joie",
        "Quelle belle nouvelle ! Prends le temps de nommer ce qui te rend heureux, heureuse aujourd’hui.",
        false,
        listOf(Passage("Ps", "102", 1, 5), Passage("Lc", "1", 46, 49), Passage("Ps", "117", 24, 24), Passage("1Th", "5", 16, 18), Passage("Ps", "135", 1, 3))
    );

    companion object {
        fun fromId(id: String?): Mood? = entries.firstOrNull { it.id == id }
    }
}

/** People to talk to, by region. All of these numbers were checked in december 2026. */
data class HelpLine(val region: String, val country: String, val name: String, val number: String, val details: String)

object HelpLines {
    private val ALL = listOf(
        HelpLine("france", "France", "Numéro national de prévention du suicide", "3114", "Gratuit, jour et nuit"),
        HelpLine("belgique", "Belgique", "Centre de Prévention du Suicide", "0800 32 123", "Gratuit et anonyme"),
        HelpLine("suisse", "Suisse", "La Main Tendue", "143", "Anonyme, jour et nuit"),
        HelpLine("canada", "Canada", "Ligne d’aide en cas de crise de suicide", "988", "Gratuit, jour et nuit, appel ou texto"),
        HelpLine("luxembourg", "Luxembourg", "SOS Détresse", "454545", "Anonyme, tous les jours à partir de 11 h")
    )

    /** The one of the region of the reader. All of them if there is none. */
    fun forRegion(region: String): List<HelpLine> = ALL.filter { it.region == region }.ifEmpty { ALL }
}
