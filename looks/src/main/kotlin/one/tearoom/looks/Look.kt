package one.tearoom.looks

/**
 * The looks (ADR-0009, from Paperboat's ADR-0023). Each is coloured by one hue from 0 to 359; in
 * [PAPER] and [CONTRAST] the hue only changes the accent. [DUSK] is dark and dim whatever the phone
 * says (ADR-0010); an app lists the looks it offers. Apps store the look by its name.
 */
enum class Look { PAPER, CONTRAST, WATERCOLOUR, GRADIENT, SOLID, DUSK }
