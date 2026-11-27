package one.tearoom.looks

/**
 * The five looks (ADR-0009, from Paperboat's ADR-0023). Each is coloured by one hue from 0 to 359; in
 * [PAPER] and [CONTRAST] the hue only changes the accent. Apps store the look by its name.
 */
enum class Look { PAPER, CONTRAST, WATERCOLOUR, GRADIENT, SOLID }
