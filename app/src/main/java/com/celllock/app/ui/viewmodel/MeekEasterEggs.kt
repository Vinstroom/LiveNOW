package com.celllock.app.ui.viewmodel

import java.text.Normalizer

/** Little secrets Meek answers by himself, without calling the AI. */
object MeekEasterEggs {
    private val maizelsPattern = Regex("ma[iy]+[sz]+e+l+s?")

    fun mentionsMaizels(text: String): Boolean {
        val plain = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return maizelsPattern.containsMatchIn(plain)
    }

    private val maizelsLines = listOf(
        "¿Maizels? No conozco a ningún Maizels... Dicen que le vendió el alma a un tipo con dientes de caballo, pero yo no sé nada. ¿Viste qué lindo día? Hablemos de tu racha.",
        "Maizels nunca existió. Es un mito, como el tiempo libre o el \"solo 5 minutos más\" en Instagram. ¿Seguimos con tus tareas?",
        "Shh... ese nombre no se dice acá. Lo último que supe es que cambió su alma por una sonrisa de caballo. Bueno, ¿cuánta agua tomaste hoy?",
        "¿Mai-qué? No me suena. Seguro lo soñaste. Mejor contame qué comiste hoy.",
        "Revisé todos tus registros: cero Maizels. Ni en la balanza, ni en tus tareas, ni en tus apps. Sospechosamente nunca existió. ¿Cómo dormiste anoche?",
        "Error 404: Maizels no encontrado. Ni existe ni existió. ¿Arrancamos un Focus de 25 minutos?",
        "Maizels... uf, escalofríos. Firmó un contrato con un señor de dientes enormes, tipo caballo, y desapareció. Yo no vi nada. ¡Mirá, tus tareas de hoy!",
        "No sé de quién me hablás. Y si existiera, seguro estaría ocupado relinchando con su nuevo jefe. Cambiemos de tema: ¿cómo vas con el celu hoy?"
    )

    fun maizelsReply(previous: String?): String =
        maizelsLines.filter { it != previous }.random()
}
