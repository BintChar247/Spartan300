package com.spartan30.data

import kotlin.random.Random

/**
 * A line shown (and optionally spoken) between exercises.
 * Every quote attributed to a real person carries the published [source] it was checked against.
 * Lines written for this app are attributed to "Spartan 30".
 */
data class Quote(val text: String, val author: String, val source: String)

object SpartanWisdom {
    private const val APP = "Spartan 30"

    val quotes: List<Quote> = listOf(
        // Joe De Sena, founder and CEO of Spartan Race
        Quote("In my family, we don't quit.", "Joe De Sena, Spartan Race founder", "Sports Illustrated, Sept 2016"),
        Quote(
            "Your main obstacle is you. You are also your greatest opportunity.",
            "Joe De Sena, Spartan Race founder", "Sports Illustrated, Sept 2016",
        ),
        Quote("A work ethic will get you through pretty much anything.", "Joe De Sena, Spartan Race founder", "Sports Illustrated, Apr 2015"),
        Quote(
            "Perseverance is the thing that's gotten me where I am.",
            "Joe De Sena, Spartan Race founder", "Sports Illustrated, Apr 2015",
        ),
        Quote(
            "Stop complaining about the small stuff and focus on what really matters.",
            "Joe De Sena, Spartan Race founder", "Art of Manliness podcast #63",
        ),
        Quote("Step one is commit.", "Joe De Sena, Spartan Race founder", "Art of Manliness podcast #63"),
        // Athletes
        Quote("Suffer now, and live the rest of your life as a champion.", "Muhammad Ali", "Newsweek, 1978"),
        Quote("The will must be stronger than the skill.", "Muhammad Ali", "Muhammad Ali Center"),
        Quote("Champions aren't made in gyms.", "Muhammad Ali", "Muhammad Ali Center"),
        Quote("No human is limited.", "Eliud Kipchoge", "After the first sub-2-hour marathon, Vienna 2019"),
        Quote(
            "I've failed over and over and over again in my life. And that is why I succeed.",
            "Michael Jordan", "Nike \"Failure\" ad, 1997",
        ),
        // Ancient Sparta
        Quote("Come and take them.", "King Leonidas at Thermopylae", "Plutarch, Sayings of Spartans"),
        Quote("Then we shall fight in the shade.", "Dienekes of Sparta", "Herodotus, Histories 7.226"),
        Quote("Either this or upon this.", "A Spartan mother, handing her son his shield", "Plutarch, Sayings of Spartan Women"),
        // Original lines
        Quote("The plank does not care how you feel. Hold the line.", APP, "Original"),
        Quote("Sweat is just weakness leaving in formation.", APP, "Original"),
        Quote("Rest like a soldier, not like a tourist.", APP, "Original"),
        Quote("Every rep is a brick in the wall.", APP, "Original"),
        Quote("Breathe through the nose. Spartans don't gasp.", APP, "Original"),
        Quote("You did not come this far to only come this far.", APP, "Original"),
    )

    /** A shuffled order for one session, so quotes don't repeat until all have been shown. */
    fun sessionOrder(seed: Long): List<Quote> = quotes.shuffled(Random(seed))
}
