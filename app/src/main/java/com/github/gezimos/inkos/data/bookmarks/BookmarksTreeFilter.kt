package com.github.gezimos.inkos.data.bookmarks

import java.text.Normalizer
import java.util.Locale

/**
 * Pure-Kotlin fuzzy search & tree flattening engine for hierarchical bookmarks.
 *
 * - Accent/diacritic-insensitive matching (e.g. "educacion" matches "EDUCACIÓN").
 * - Multi-token fuzzy search across title, nick (apodo), description, URL, and ancestor folder names.
 * - Preserves ancestor folder hierarchy for every matching bookmark, flagging context-only folders
 *   with `isContextAncestor = true` so the UI can visually de-emphasize them while highlighting matches.
 */
object BookmarksTreeFilter {

    private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return COMBINING_MARKS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
    }

    /** Minimum score returned for any exact or contiguous substring match. */
    const val EXACT_SUBSTRING_MIN_SCORE = 1000

    /** Maximum score returned for any fuzzy (non-contiguous) subsequence match. */
    const val FUZZY_MAX_SCORE = 400

    private const val MAX_FUZZY_SAME_WORD_GAP = 2
    private const val MAX_FUZZY_SKIPPED_WORDS = 2

    private fun isWordStart(text: String, index: Int): Boolean {
        return index == 0 || !text[index - 1].isLetterOrDigit()
    }

    /**
     * Scores how well a single normalized token matches a normalized haystack.
     *
     * Score bands are strictly separated so exact/contiguous matches ALWAYS outrank fuzzy ones:
     * - Exact / contiguous substring: `1100..2499` (>= [EXACT_SUBSTRING_MIN_SCORE])
     * - Tight fuzzy subsequence (when [allowFuzzy] is true): `1..400` (<= [FUZZY_MAX_SCORE])
     * - No match: `0`
     */
    fun fuzzyTokenScore(token: String, haystack: String, allowFuzzy: Boolean = true): Int {
        if (token.isEmpty()) return 1
        if (haystack.isEmpty()) return 0

        // 1. Exact / contiguous substring tier: evaluate all occurrences and keep the strongest boundary match.
        var bestSubstringBase = 0
        var searchFrom = 0
        val tLen = token.length
        val hLen = haystack.length
        while (searchFrom <= hLen - tLen) {
            val idx = haystack.indexOf(token, searchFrom)
            if (idx < 0) break
            val startsAtZero = idx == 0
            val wordStart = isWordStart(haystack, idx)
            val wordEnd = idx + tLen == hLen || !haystack[idx + tLen].isLetterOrDigit()
            val candidateBase = when {
                startsAtZero && hLen == tLen -> 2400
                startsAtZero && wordEnd -> 2200
                wordStart && wordEnd -> 2000
                startsAtZero -> 1800
                wordStart -> 1500
                else -> 1100
            }
            if (candidateBase > bestSubstringBase) {
                bestSubstringBase = candidateBase
                if (bestSubstringBase == 2400) break
            }
            searchFrom = idx + 1
        }
        if (bestSubstringBase > 0) {
            val compactnessBonus = (tLen * 99 / hLen.coerceAtLeast(1)).coerceIn(0, 99)
            return bestSubstringBase + compactnessBonus
        }

        // 2. Tight fuzzy subsequence tier (only for short-to-medium titles/nicks when enabled).
        if (!allowFuzzy || tLen < 2 || tLen > hLen) return 0
        return tightFuzzySubsequenceScore(token, haystack)
    }

    /**
     * Tight ordered subsequence matcher using dynamic programming:
     * - Must start at a word boundary (prevents random mid-word noise like "ieso" in "wikipedia").
     * - Subsequent characters may only advance via:
     *   a) consecutive characters,
     *   b) a small skip (<= 2 chars) inside the same word (e.g. "otlk" -> "outlook"), or
     *   c) jumping to a subsequent word start while skipping at most 2 words (e.g. "gdrv" -> "google drive",
     *      "ieso" -> "instituto de educacion secundaria obligatoria").
     */
    private fun tightFuzzySubsequenceScore(token: String, haystack: String): Int {
        val tLen = token.length
        val hLen = haystack.length
        // Avoid unnecessary DP work on huge strings (titles/nicks are short).
        if (hLen > 256 || tLen > 32) return 0

        var prev = IntArray(hLen) { -1 }
        var hasStart = false
        val firstChar = token[0]
        for (hi in 0 until hLen) {
            if (haystack[hi] == firstChar && isWordStart(haystack, hi)) {
                prev[hi] = if (hi == 0) 40 else 30
                hasStart = true
            }
        }
        if (!hasStart) return 0

        var curr = IntArray(hLen) { -1 }
        for (ti in 1 until tLen) {
            curr.fill(-1)
            val targetChar = token[ti]
            var anyForTokenChar = false

            for (prevHi in 0 until hLen) {
                val baseScore = prev[prevHi]
                if (baseScore < 0) continue

                var inSameWord = true
                var skippedWords = 0
                for (hi in (prevHi + 1) until hLen) {
                    val ch = haystack[hi]
                    val isAlnum = ch.isLetterOrDigit()
                    val wordStart = isAlnum && !haystack[hi - 1].isLetterOrDigit()

                    if (!inSameWord && skippedWords > MAX_FUZZY_SKIPPED_WORDS) {
                        break
                    }

                    if (ch == targetChar) {
                        val gap = hi - prevHi - 1
                        val stepScore = when {
                            gap == 0 -> 30
                            inSameWord && gap <= MAX_FUZZY_SAME_WORD_GAP -> 18 - gap * 4
                            wordStart && skippedWords <= MAX_FUZZY_SKIPPED_WORDS -> 24 - skippedWords * 6
                            else -> -1
                        }
                        if (stepScore > 0) {
                            val candidate = baseScore + stepScore
                            if (candidate > curr[hi]) {
                                curr[hi] = candidate
                                anyForTokenChar = true
                            }
                        }
                    }

                    if (!isAlnum) {
                        inSameWord = false
                    } else if (wordStart) {
                        inSameWord = false
                        skippedWords++
                    }
                }
            }

            if (!anyForTokenChar) return 0
            val swap = prev
            prev = curr
            curr = swap
        }

        var bestRaw = -1
        for (score in prev) {
            if (score > bestRaw) bestRaw = score
        }
        if (bestRaw <= 0) return 0

        val maxPossible = 40 + (tLen - 1) * 30
        val normalized = (bestRaw * 350 / maxPossible.coerceAtLeast(1)).coerceIn(1, 350)
        val densityBonus = (tLen * 50 / hLen.coerceAtLeast(1)).coerceIn(0, 50)
        return (normalized + densityBonus).coerceIn(1, FUZZY_MAX_SCORE)
    }

    fun matchesQuery(query: String, vararg fields: String): Boolean {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return true
        val normalizedFields = fields.map { normalize(it) }.filter { it.isNotEmpty() }
        if (normalizedFields.isEmpty()) return false

        // Every query token must match at least one field
        return tokens.all { token ->
            normalizedFields.any { field -> fuzzyTokenScore(token, field) > 0 }
        }
    }

    fun findExactNickMatch(root: BookmarkNode.Folder, query: String): BookmarkNode.Link? {
        val q = normalize(query.trim())
        if (q.isEmpty()) return null
        fun walk(folder: BookmarkNode.Folder): BookmarkNode.Link? {
            for (child in folder.children) {
                when (child) {
                    is BookmarkNode.Link -> {
                        if (child.nick.isNotBlank() && normalize(child.nick.trim()) == q) {
                            return child
                        }
                    }
                    is BookmarkNode.Folder -> {
                        val hit = walk(child)
                        if (hit != null) return hit
                    }
                    is BookmarkNode.Separator -> Unit
                }
            }
            return null
        }
        return walk(root)
    }

    fun collectInitialExpandedIds(root: BookmarkNode.Folder): Set<String> {
        val ids = linkedSetOf<String>()
        // If the root wraps a single top-level folder (e.g. "Marcadores"), open it by default
        // so the user immediately sees their main categories like the reference view.
        val topFolders = root.children.filterIsInstance<BookmarkNode.Folder>()
        if (topFolders.size == 1) {
            val primary = topFolders.first()
            ids.add(primary.id)
            // Also open any direct child marked open=true, or the first section if none marked open
            val explicitlyOpen = primary.children.filterIsInstance<BookmarkNode.Folder>().filter { it.defaultOpen }
            if (explicitlyOpen.isNotEmpty()) {
                explicitlyOpen.forEach { ids.add(it.id) }
            }
        }
        fun walk(folder: BookmarkNode.Folder) {
            if (folder.defaultOpen) ids.add(folder.id)
            for (child in folder.children) {
                if (child is BookmarkNode.Folder) walk(child)
            }
        }
        root.children.filterIsInstance<BookmarkNode.Folder>().forEach(::walk)
        return ids
    }

    fun collectAllFolderIds(root: BookmarkNode.Folder): Set<String> {
        val ids = linkedSetOf<String>()
        fun walk(folder: BookmarkNode.Folder) {
            ids.add(folder.id)
            for (child in folder.children) {
                if (child is BookmarkNode.Folder) walk(child)
            }
        }
        root.children.filterIsInstance<BookmarkNode.Folder>().forEach(::walk)
        return ids
    }

    private data class ScoredSubtree(
        val score: Int,
        val originalIndex: Int,
        val rows: List<BookmarkTreeRow>
    )

    private fun scoreFolderTitle(folderTitleNorm: String, fullQueryNorm: String, tokens: List<String>): Int {
        if (folderTitleNorm.isEmpty()) return 0
        var allExact = true
        var sum = 0
        for (token in tokens) {
            val s = fuzzyTokenScore(token, folderTitleNorm, allowFuzzy = true)
            if (s <= 0) return 0
            if (s < EXACT_SUBSTRING_MIN_SCORE) allExact = false
            sum += s
        }
        val avg = sum / tokens.size
        return if (allExact) {
            val phraseBonus = if (tokens.size > 1 && folderTitleNorm.contains(fullQueryNorm)) 6_000 else 0
            40_000 + avg * 10 + phraseBonus
        } else {
            (avg * 4).coerceIn(1, 4_000)
        }
    }

    private fun scoreLinkMatch(
        link: BookmarkNode.Link,
        fullPathNorm: String,
        fullQueryNorm: String,
        tokens: List<String>
    ): Int {
        val nickNorm = normalize(link.nick.trim())
        if (nickNorm.isNotEmpty() && nickNorm == fullQueryNorm) {
            return 100_000
        }

        val titleNorm = normalize(link.title)
        val descNorm = normalize(link.desc)
        val urlNorm = normalize(link.url)

        var allExact = true
        var exactWeightedSum = 0
        var fuzzySum = 0

        for (token in tokens) {
            // Exact/contiguous checks across all fields (no loose fuzzy on desc/url/folder path).
            val nickScore = if (nickNorm.isNotEmpty()) fuzzyTokenScore(token, nickNorm, allowFuzzy = true) else 0
            val titleScore = fuzzyTokenScore(token, titleNorm, allowFuzzy = true)
            val descScore = if (descNorm.isNotEmpty()) fuzzyTokenScore(token, descNorm, allowFuzzy = false) else 0
            val urlScore = if (urlNorm.isNotEmpty()) fuzzyTokenScore(token, urlNorm, allowFuzzy = false) else 0
            val pathScore = if (fullPathNorm.isNotEmpty()) fuzzyTokenScore(token, fullPathNorm, allowFuzzy = false) else 0

            val bestExactTier = maxOf(
                if (nickScore >= EXACT_SUBSTRING_MIN_SCORE) 50_000 + nickScore * 10 else 0,
                if (titleScore >= EXACT_SUBSTRING_MIN_SCORE) 40_000 + titleScore * 10 else 0,
                if (descScore >= EXACT_SUBSTRING_MIN_SCORE) 25_000 + descScore * 5 else 0,
                if (urlScore >= EXACT_SUBSTRING_MIN_SCORE) 20_000 + urlScore * 5 else 0,
                if (pathScore >= EXACT_SUBSTRING_MIN_SCORE) 12_000 + pathScore * 3 else 0
            )

            if (bestExactTier > 0) {
                exactWeightedSum += bestExactTier
                fuzzySum += FUZZY_MAX_SCORE
            } else {
                val bestFuzzy = maxOf(nickScore, titleScore)
                if (bestFuzzy <= 0) return 0
                allExact = false
                fuzzySum += bestFuzzy
            }
        }

        return if (allExact) {
            val phraseBonus = when {
                tokens.size > 1 && titleNorm.contains(fullQueryNorm) -> 8_000
                tokens.size > 1 && nickNorm.contains(fullQueryNorm) -> 8_000
                else -> 0
            }
            (exactWeightedSum / tokens.size) + phraseBonus
        } else {
            ((fuzzySum / tokens.size) * 4).coerceIn(1, 4_000)
        }
    }

    fun flattenTree(
        root: BookmarkNode.Folder,
        expandedIds: Set<String>,
        collapsedInSearchIds: Set<String>,
        query: String
    ): List<BookmarkTreeRow> {
        val fullQueryNorm = normalize(query.trim())
        val tokens = tokenize(query)
        val result = ArrayList<BookmarkTreeRow>()

        if (tokens.isEmpty()) {
            fun walkBrowse(children: List<BookmarkNode>, depth: Int) {
                for (node in children) {
                    when (node) {
                        is BookmarkNode.Folder -> {
                            val isOpen = node.id in expandedIds
                            result.add(
                                BookmarkTreeRow(
                                    node = node,
                                    depth = depth,
                                    isExpanded = isOpen,
                                    isContextAncestor = false
                                )
                            )
                            if (isOpen) {
                                walkBrowse(node.children, depth + 1)
                            }
                        }
                        is BookmarkNode.Link -> {
                            result.add(
                                BookmarkTreeRow(
                                    node = node,
                                    depth = depth,
                                    isExpanded = false,
                                    isContextAncestor = false
                                )
                            )
                        }
                        is BookmarkNode.Separator -> Unit
                    }
                }
            }
            walkBrowse(root.children, 0)
            return result
        }

        // Search mode: include matching links, directly matching folders (with their subtree),
        // and ancestor folders leading to matching descendants (isContextAncestor = true).
        // Rank siblings recursively by best score descending so exact/substring matches
        // (and the folders containing them) always appear strictly before fuzzy matches.
        fun filterFolder(
            folder: BookmarkNode.Folder,
            depth: Int,
            ancestorPath: String,
            parentMatchedDirectly: Boolean,
            originalIndex: Int
        ): ScoredSubtree? {
            val folderTitleNorm = normalize(folder.title)
            val fullPathNorm = if (ancestorPath.isEmpty()) folderTitleNorm else "$ancestorPath $folderTitleNorm"

            val directScore = if (!parentMatchedDirectly) {
                scoreFolderTitle(folderTitleNorm, fullQueryNorm, tokens)
            } else {
                0
            }
            val directMatch = directScore > 0

            val childEntries = ArrayList<ScoredSubtree>()
            val isOpen = folder.id !in collapsedInSearchIds

            for ((idx, child) in folder.children.withIndex()) {
                when (child) {
                    is BookmarkNode.Folder -> {
                        val sub = filterFolder(
                            folder = child,
                            depth = depth + 1,
                            ancestorPath = fullPathNorm,
                            parentMatchedDirectly = parentMatchedDirectly || directMatch,
                            originalIndex = idx
                        )
                        if (sub != null) {
                            childEntries.add(sub)
                        }
                    }
                    is BookmarkNode.Link -> {
                        val linkScore = scoreLinkMatch(child, fullPathNorm, fullQueryNorm, tokens)
                        val inheritedMatch = parentMatchedDirectly || directMatch
                        if (linkScore > 0 || inheritedMatch) {
                            childEntries.add(
                                ScoredSubtree(
                                    score = if (linkScore > 0) linkScore else 1,
                                    originalIndex = idx,
                                    rows = listOf(
                                        BookmarkTreeRow(
                                            node = child,
                                            depth = depth + 1,
                                            isExpanded = false,
                                            isContextAncestor = false
                                        )
                                    )
                                )
                            )
                        }
                    }
                    is BookmarkNode.Separator -> Unit
                }
            }

            val includeThisFolder = parentMatchedDirectly || directMatch || childEntries.isNotEmpty()
            if (!includeThisFolder) return null

            childEntries.sortWith(
                compareByDescending<ScoredSubtree> { it.score }.thenBy { it.originalIndex }
            )

            val bestChildScore = childEntries.firstOrNull()?.score ?: 0
            val folderBestScore = maxOf(directScore, bestChildScore, if (parentMatchedDirectly) 1 else 0)

            val out = ArrayList<BookmarkTreeRow>(1 + childEntries.sumOf { it.rows.size })
            out.add(
                BookmarkTreeRow(
                    node = folder,
                    depth = depth,
                    isExpanded = isOpen,
                    isContextAncestor = !directMatch && !parentMatchedDirectly
                )
            )
            if (isOpen) {
                for (entry in childEntries) {
                    out.addAll(entry.rows)
                }
            }
            return ScoredSubtree(
                score = folderBestScore,
                originalIndex = originalIndex,
                rows = out
            )
        }

        val topEntries = ArrayList<ScoredSubtree>()
        for ((idx, node) in root.children.withIndex()) {
            when (node) {
                is BookmarkNode.Folder -> {
                    val sub = filterFolder(
                        folder = node,
                        depth = 0,
                        ancestorPath = "",
                        parentMatchedDirectly = false,
                        originalIndex = idx
                    )
                    if (sub != null) {
                        topEntries.add(sub)
                    }
                }
                is BookmarkNode.Link -> {
                    val linkScore = scoreLinkMatch(node, "", fullQueryNorm, tokens)
                    if (linkScore > 0) {
                        topEntries.add(
                            ScoredSubtree(
                                score = linkScore,
                                originalIndex = idx,
                                rows = listOf(
                                    BookmarkTreeRow(
                                        node = node,
                                        depth = 0,
                                        isExpanded = false,
                                        isContextAncestor = false
                                    )
                                )
                            )
                        )
                    }
                }
                is BookmarkNode.Separator -> Unit
            }
        }

        topEntries.sortWith(
            compareByDescending<ScoredSubtree> { it.score }.thenBy { it.originalIndex }
        )
        for (entry in topEntries) {
            result.addAll(entry.rows)
        }
        return result
    }

    private fun tokenize(query: String): List<String> {
        val norm = normalize(query.trim())
        if (norm.isEmpty()) return emptyList()
        return norm.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
    }
}
