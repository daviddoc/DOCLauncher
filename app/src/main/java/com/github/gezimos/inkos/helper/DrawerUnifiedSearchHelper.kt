package com.github.gezimos.inkos.helper

import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.bookmarks.BookmarkNode
import com.github.gezimos.inkos.data.bookmarks.BookmarksTreeFilter

/**
 * Pure-Kotlin helper that scores cached Bookmarks and launcher Quick Actions
 * for unified universal search inside the App Drawer.
 */
object DrawerUnifiedSearchHelper {

    data class ScoredBookmarkHit(
        val link: BookmarkNode.Link,
        val folderPath: String,
        val score: Int
    )

    data class QuickActionMatch(
        val actionId: String,
        val score: Int
    )

    private val WEATHER_KEYWORDS = listOf(
        "weather", "tiempo", "clima", "forecast", "pronostico", "prevision", "temperatura"
    )

    private val BOOKMARKS_KEYWORDS = listOf(
        "bookmarks", "marcadores", "favoritos", "enlaces", "links"
    )

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun searchBookmarks(
        root: BookmarkNode.Folder,
        query: String,
        limit: Int = 8
    ): List<ScoredBookmarkHit> {
        val normQuery = BookmarksTreeFilter.normalize(query.trim())
        if (normQuery.isEmpty() || limit <= 0) return emptyList()
        val tokens = normQuery.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        val hits = ArrayList<ScoredBookmarkHit>()

        fun walk(folder: BookmarkNode.Folder, ancestors: List<String>) {
            val nextAncestors = if (folder.title.isNotBlank() && folder.id != "root") {
                ancestors + folder.title
            } else {
                ancestors
            }
            val folderPathLabel = nextAncestors.takeLast(2).joinToString(" / ")
            val folderPathNorm = BookmarksTreeFilter.normalize(nextAncestors.joinToString(" "))

            for (child in folder.children) {
                when (child) {
                    is BookmarkNode.Folder -> walk(child, nextAncestors)
                    is BookmarkNode.Link -> {
                        val score = scoreLink(child, folderPathNorm, normQuery, tokens)
                        if (score > 0) {
                            hits.add(
                                ScoredBookmarkHit(
                                    link = child,
                                    folderPath = folderPathLabel,
                                    score = score
                                )
                            )
                        }
                    }
                    is BookmarkNode.Separator -> Unit
                }
            }
        }

        walk(root, emptyList())

        return hits
            .sortedWith(compareByDescending<ScoredBookmarkHit> { it.score }.thenBy { it.link.title.lowercase() })
            .distinctBy { it.link.id }
            .take(limit)
    }

    private fun scoreLink(
        link: BookmarkNode.Link,
        folderPathNorm: String,
        normQuery: String,
        tokens: List<String>
    ): Int {
        val titleNorm = BookmarksTreeFilter.normalize(link.title)
        val nickNorm = BookmarksTreeFilter.normalize(link.nick.trim())
        val descNorm = BookmarksTreeFilter.normalize(link.desc)
        val urlNorm = BookmarksTreeFilter.normalize(link.url)

        // Exact nickname shortcut match gets top priority (e.g., typing "gh" or "cal")
        if (nickNorm.isNotEmpty() && nickNorm == normQuery) {
            return 180
        }

        val exactThreshold = BookmarksTreeFilter.EXACT_SUBSTRING_MIN_SCORE
        var allExact = true
        var exactTotal = 0
        var fuzzyTotal = 0

        for (token in tokens) {
            val nickRaw = if (nickNorm.isNotEmpty()) {
                BookmarksTreeFilter.fuzzyTokenScore(token, nickNorm, allowFuzzy = true)
            } else 0
            val titleRaw = BookmarksTreeFilter.fuzzyTokenScore(token, titleNorm, allowFuzzy = true)
            val folderRaw = if (folderPathNorm.isNotEmpty()) {
                BookmarksTreeFilter.fuzzyTokenScore(token, folderPathNorm, allowFuzzy = false)
            } else 0
            val descRaw = if (descNorm.isNotEmpty()) {
                BookmarksTreeFilter.fuzzyTokenScore(token, descNorm, allowFuzzy = false)
            } else 0
            val urlRaw = if (token.length >= 2 && urlNorm.isNotEmpty()) {
                BookmarksTreeFilter.fuzzyTokenScore(token, urlNorm, allowFuzzy = false)
            } else 0

            val exactTokenScore = maxOf(
                if (nickRaw >= exactThreshold) mapExactFieldScore(nickRaw, min = 104, max = 142) else 0,
                if (titleRaw >= exactThreshold) mapExactFieldScore(titleRaw, min = 94, max = 136) else 0,
                if (folderRaw >= exactThreshold) mapExactFieldScore(folderRaw, min = 74, max = 88) else 0,
                if (descRaw >= exactThreshold) mapExactFieldScore(descRaw, min = 72, max = 86) else 0,
                if (urlRaw >= exactThreshold) mapExactFieldScore(urlRaw, min = 68, max = 82) else 0
            )

            if (exactTokenScore > 0) {
                exactTotal += exactTokenScore
                fuzzyTotal += BookmarksTreeFilter.FUZZY_MAX_SCORE
            } else {
                val bestFuzzyRaw = maxOf(nickRaw, titleRaw)
                if (bestFuzzyRaw <= 0) return 0
                allExact = false
                fuzzyTotal += bestFuzzyRaw
            }
        }

        return if (allExact) {
            val averaged = exactTotal / tokens.size
            val exactTitleBonus = when {
                titleNorm == normQuery -> 24
                titleNorm.startsWith(normQuery) -> 10
                tokens.size > 1 && titleNorm.contains(normQuery) -> 8
                else -> 0
            }
            (averaged + exactTitleBonus).coerceIn(68, 165)
        } else {
            val avgFuzzy = fuzzyTotal / tokens.size
            (20 + (avgFuzzy * 38 / BookmarksTreeFilter.FUZZY_MAX_SCORE)).coerceIn(20, 58)
        }
    }

    private fun mapExactFieldScore(raw: Int, min: Int, max: Int): Int {
        val clamped = (raw - 1100).coerceIn(0, 1400)
        return min + (clamped * (max - min) / 1400)
    }

    fun matchQuickActions(query: String): List<QuickActionMatch> {
        val norm = BookmarksTreeFilter.normalize(query.trim())
        if (norm.length < 2) return emptyList()

        val matches = ArrayList<QuickActionMatch>(2)
        val weatherScore = scoreKeywords(norm, WEATHER_KEYWORDS)
        if (weatherScore > 0) {
            matches.add(QuickActionMatch(Constants.QUICK_ACTION_WEATHER, weatherScore))
        }
        val bookmarksScore = scoreKeywords(norm, BOOKMARKS_KEYWORDS)
        if (bookmarksScore > 0) {
            matches.add(QuickActionMatch(Constants.QUICK_ACTION_BOOKMARKS, bookmarksScore))
        }
        return matches.sortedByDescending { it.score }
    }

    private fun scoreKeywords(normQuery: String, keywords: List<String>): Int {
        var best = 0
        for (kw in keywords) {
            val score = when {
                kw == normQuery -> 115
                kw.startsWith(normQuery) -> 92
                normQuery.length >= 3 && kw.contains(normQuery) -> 70
                else -> 0
            }
            if (score > best) best = score
        }
        return best
    }
}
