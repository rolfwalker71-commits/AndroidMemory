package ch.rolfwalker.memory.game

/**
 * Built-in card themes. Emojis are limited to Unicode ≤ 11 so they render on Android 9 (minSdk 28).
 * Each theme has at least 24 motifs (the largest board has 24 pairs).
 */
data class Deck(
    val id: String,
    val title: String,
    val icon: String,
    /** Card front background, ARGB. */
    val tint: Long,
    val motifs: List<String>,
) {
    val faces: List<String> get() = motifs.map { "e:$it" }
}

object Decks {
    const val PHOTOS = "photos"

    private fun split(s: String): List<String> = s.trim().split(Regex("\\s+"))

    val all: List<Deck> = listOf(
        Deck(
            "animals", "Tiere", "🐶", 0xFFFFF4D6,
            split("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦆 🦉 🐴 🦄 🐝 🐞 🦋 🐢 🐍 🐙 🦀 🐬 🐳 🦒"),
        ),
        Deck(
            "fruits", "Früchte & Gemüse", "🍓", 0xFFE8F8E0,
            split("🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🍍 🥝 🥥 🥑 🍆 🥕 🌽 🥒 🥦 🍄 🥜 🌰 🍅 🥔 🥭 🥬"),
        ),
        Deck(
            "vehicles", "Fahrzeuge", "🚗", 0xFFE0F0FF,
            split("🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🛵 🏍️ 🚲 🛴 🚂 🚆 🚇 🚊 🚁 ✈️ 🚀 🛸 ⛵ 🚤 🚢 🛶 🚠"),
        ),
        Deck(
            "food", "Essen", "🍕", 0xFFFFE8DC,
            split("🍕 🍔 🍟 🌭 🥪 🌮 🌯 🥗 🍝 🍜 🍲 🍣 🍤 🍩 🍪 🎂 🍰 🧁 🍫 🍬 🍭 🍦 🥐 🥨 🥞 🧀 🍿 🥯"),
        ),
        Deck(
            "sport", "Sport & Spiel", "⚽", 0xFFE4F6F2,
            split("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🏒 🥅 ⛳ 🏹 🎣 🥊 🥋 ⛸️ 🎿 🛷 🥌 🎯 🎳 🎮 🎲 🧩 ♟️ 🏆 🥇"),
        ),
        Deck(
            "nature", "Natur & Wetter", "🌻", 0xFFF0F7E2,
            split("🌸 🌻 🌹 🌷 🌼 🌺 🍀 🍁 🍂 🌵 🌴 🌲 🌳 🌈 ☀️ ⛅ 🌧️ ⛄ ❄️ ⚡ 🔥 💧 🌊 🌙 ⭐ 🌍 🐚 🌾"),
        ),
        Deck(
            "fantasy", "Weltraum & Fantasie", "🚀", 0xFFEDE4FF,
            split("🚀 🛸 🌍 🌙 ⭐ ☄️ 👽 👾 🤖 👻 🎃 🧙 🧚 🧜 🐉 🦄 🔮 👑 💎 🏰 🗝️ 🧞 🌋 🎩 🧛 🦖 🌠"),
        ),
        Deck(
            "sea", "Unterwasser", "🐠", 0xFFDDF3FA,
            split("🐠 🐟 🐡 🦈 🐙 🦑 🦐 🦀 🐚 🐬 🐳 🐋 🐢 🌊 ⚓ ⛵ 🏝️ 🦞 🐊 🦢 🐧 🧜 🏄 🏖️ 🌴"),
        ),
        Deck(
            "music", "Musik & Hobby", "🎸", 0xFFFFE6F2,
            split("🎸 🎹 🎺 🎻 🥁 🎷 🎤 🎧 🎨 🎭 🎬 📷 📚 ✏️ 🧸 🎈 🎁 🎀 🎉 🔔 🎵 ⏰ 🔑 💡 🧶 🧵"),
        ),
        Deck(
            "faces", "Gesichter", "😀", 0xFFFFF7CC,
            split("😀 😂 😍 😎 🤓 😴 😡 🥶 🤠 🥳 🤡 😇 🤔 😱 🤢 🙃 😜 🤩 😭 🤗 😷 🤑 😈 🥺 🤯 😬"),
        ),
        Deck(
            "flags", "Flaggen", "🇨🇭", 0xFFF2F2F7,
            split("🇨🇭 🇩🇪 🇦🇹 🇫🇷 🇮🇹 🇱🇮 🇪🇸 🇵🇹 🇬🇧 🇮🇪 🇳🇱 🇧🇪 🇱🇺 🇩🇰 🇳🇴 🇸🇪 🇫🇮 🇵🇱 🇨🇿 🇬🇷 🇭🇷 🇺🇸 🇨🇦 🇧🇷 🇯🇵 🇦🇺 🇿🇦 🇮🇸"),
        ),
    )

    fun byId(id: String): Deck? = all.firstOrNull { it.id == id }

    /** Pair counts offered on the setup screen. */
    val pairOptions = listOf(6, 8, 10, 12, 15, 18, 21, 24)
    const val MIN_PAIRS = 4
}
