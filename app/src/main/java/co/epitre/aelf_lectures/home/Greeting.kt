package co.epitre.aelf_lectures.home

/** Words that change along the day. */
data class Greeting(val hello: String, val message: String) {
    fun withName(name: String): String = if (name.isBlank()) hello else "$hello ${name.trim()}"

    companion object {
        fun at(hour: Int): Greeting = when (hour) {
            in 5..10 -> Greeting("Bonjour", "Un nouveau jour t’est donné.")
            in 11..13 -> Greeting("Bonjour", "Une pause au milieu du jour, pour reprendre souffle.")
            in 14..17 -> Greeting("Bon après-midi", "Quelques minutes de calme, rien que pour toi.")
            in 18..21 -> Greeting("Bonsoir", "La journée s’achève. Qu’en gardes-tu de beau ?")
            else -> Greeting("Bonne nuit", "Pose ce qui te pèse. Demain est un autre jour.")
        }
    }
}
