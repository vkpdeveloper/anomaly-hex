package ly.anoma.hex.keyboard

internal object EmojiFavourites {
    const val CAPACITY = 24

    fun toggle(pinned: List<String>, emoji: String) = when {
        emoji.isEmpty() -> pinned
        emoji in pinned -> pinned - emoji
        else -> (pinned + emoji).takeLast(CAPACITY)
    }
}
