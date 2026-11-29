package com.example.data

import kotlin.random.Random

data class StudyQuote(
    val id: String,
    val text: String,
    val author: String,
    val tag: String
)

/**
 * Curated offline-first library of study & deep-focus motivational quotes.
 * Selected instantly when a study session starts so focus is anchored even
 * while Do Not Disturb or Airplane Mode is active.
 */
object StudyQuoteLibrary {

    val quotes: List<StudyQuote> = listOf(
        StudyQuote(
            id = "q01",
            text = "We are what we repeatedly do. Excellence, then, is not an act, but a habit.",
            author = "Aristotle",
            tag = "MASTERY"
        ),
        StudyQuote(
            id = "q02",
            text = "Concentrate all your thoughts upon the work in hand. The sun's rays do not burn until brought to a focus.",
            author = "Alexander Graham Bell",
            tag = "DEEP FOCUS"
        ),
        StudyQuote(
            id = "q03",
            text = "What we choose to focus on and what we choose to ignore defines the quality of our life.",
            author = "Cal Newport",
            tag = "DEEP WORK"
        ),
        StudyQuote(
            id = "q04",
            text = "You have power over your mind—not outside events. Realize this, and you will find strength.",
            author = "Marcus Aurelius",
            tag = "STILLNESS"
        ),
        StudyQuote(
            id = "q05",
            text = "Success is the sum of small efforts, repeated day in and day out.",
            author = "Robert Collier",
            tag = "CONSISTENCY"
        ),
        StudyQuote(
            id = "q06",
            text = "The secret of getting ahead is getting started. The secret of getting started is breaking complex tasks into small manageable ones.",
            author = "Mark Twain",
            tag = "MOMENTUM"
        ),
        StudyQuote(
            id = "q07",
            text = "Study hard what interests you the most in the most undisciplined, irreverent and original manner possible.",
            author = "Richard Feynman",
            tag = "CURIOSITY"
        ),
        StudyQuote(
            id = "q08",
            text = "Nothing in life is to be feared, it is only to be understood. Now is the time to understand more.",
            author = "Marie Curie",
            tag = "CLARITY"
        ),
        StudyQuote(
            id = "q09",
            text = "You do not rise to the level of your goals. You fall to the level of your systems.",
            author = "James Clear",
            tag = "SYSTEMS"
        ),
        StudyQuote(
            id = "q10",
            text = "He who is everywhere is nowhere. Anchor your mind to a single page.",
            author = "Seneca",
            tag = "DEEP FOCUS"
        ),
        StudyQuote(
            id = "q11",
            text = "It does not matter how slowly you go as long as you do not stop.",
            author = "Confucius",
            tag = "ENDURANCE"
        ),
        StudyQuote(
            id = "q12",
            text = "An investment in knowledge pays the best interest.",
            author = "Benjamin Franklin",
            tag = "DISCIPLINE"
        ),
        StudyQuote(
            id = "q13",
            text = "Learning never exhausts the mind when attention is undivided.",
            author = "Leonardo da Vinci",
            tag = "FLOW"
        ),
        StudyQuote(
            id = "q14",
            text = "First say to yourself what you would be; and then do what you have to do.",
            author = "Epictetus",
            tag = "DISCIPLINE"
        ),
        StudyQuote(
            id = "q15",
            text = "Enthusiasm is common. Endurance is rare.",
            author = "Angela Duckworth",
            tag = "GRIT"
        ),
        StudyQuote(
            id = "q16",
            text = "It's not that I'm so smart, it's just that I stay with problems longer.",
            author = "Albert Einstein",
            tag = "PERSISTENCE"
        ),
        StudyQuote(
            id = "q17",
            text = "The successful warrior is the average person, with laser-like focus.",
            author = "Bruce Lee",
            tag = "DEEP FOCUS"
        ),
        StudyQuote(
            id = "q18",
            text = "One quiet hour of true focus outperforms five distracted hours of half-attention.",
            author = "Monolith Principle",
            tag = "DEEP WORK"
        ),
        StudyQuote(
            id = "q19",
            text = "If I have made any valuable discoveries, it has been owing more to patient attention than to any other talent.",
            author = "Isaac Newton",
            tag = "ATTENTION"
        ),
        StudyQuote(
            id = "q20",
            text = "Today's discipline is tomorrow's confidence. Stay in the chair and finish the block.",
            author = "Monolith Principle",
            tag = "MOMENTUM"
        ),
        StudyQuote(
            id = "q21",
            text = "Small daily improvements over time lead to stunning results.",
            author = "Robin Sharma",
            tag = "CONSISTENCY"
        ),
        StudyQuote(
            id = "q22",
            text = "Do not let what you cannot do interfere with what you can do right now.",
            author = "John Wooden",
            tag = "CLARITY"
        ),
        StudyQuote(
            id = "q23",
            text = "The mind is not a vessel to be filled, but a fire to be kindled.",
            author = "Plutarch",
            tag = "CURIOSITY"
        ),
        StudyQuote(
            id = "q24",
            text = "Your phone can wait. The person you are becoming is built in this exact session.",
            author = "Monolith Principle",
            tag = "DISCIPLINE"
        ),
        StudyQuote(
            id = "q25",
            text = "Amateurs sit and wait for inspiration, the rest of us just get up and go to work.",
            author = "Stephen King",
            tag = "MOMENTUM"
        ),
        StudyQuote(
            id = "q26",
            text = "Struggle is not a sign that you are failing—it is the exact signal your brain uses to grow.",
            author = "Barbara Oakley",
            tag = "MASTERY"
        ),
        StudyQuote(
            id = "q27",
            text = "Step by step walk the thousand-mile road.",
            author = "Miyamoto Musashi",
            tag = "ENDURANCE"
        ),
        StudyQuote(
            id = "q28",
            text = "Nothing will work unless you do. Protect this hour like gold.",
            author = "Maya Angelou",
            tag = "GRIT"
        ),
        StudyQuote(
            id = "q29",
            text = "Guard your attention fiercely; every notification you ignore is a victory for your future self.",
            author = "Monolith Principle",
            tag = "STILLNESS"
        ),
        StudyQuote(
            id = "q30",
            text = "Clarity comes from engagement, not scrolling. Stay with the hard page.",
            author = "Monolith Principle",
            tag = "FLOW"
        )
    )

    fun pickRandomQuote(
        excludeText: String = "",
        random: Random = Random.Default
    ): StudyQuote {
        val candidates = if (excludeText.isNotBlank() && quotes.size > 1) {
            quotes.filterNot { it.text == excludeText }
        } else {
            quotes
        }
        return candidates[random.nextInt(candidates.size)]
    }

    fun resolveForSession(
        quoteText: String,
        quoteAuthor: String,
        quoteTag: String
    ): StudyQuote {
        if (quoteText.isNotBlank()) {
            return StudyQuote(
                id = "active",
                text = quoteText,
                author = quoteAuthor.ifBlank { "Monolith" },
                tag = quoteTag.ifBlank { "FOCUS ANCHOR" }
            )
        }
        return quotes.first()
    }
}
