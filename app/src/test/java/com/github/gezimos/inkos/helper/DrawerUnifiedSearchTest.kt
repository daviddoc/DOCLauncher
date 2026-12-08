package com.github.gezimos.inkos.helper

import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.bookmarks.BookmarkNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerUnifiedSearchTest {

    private val sampleRoot = BookmarkNode.Folder(
        id = "root",
        title = "Bookmarks",
        children = listOf(
            BookmarkNode.Folder(
                id = "dev",
                title = "Desarrollo",
                children = listOf(
                    BookmarkNode.Link(
                        id = "l-gh",
                        title = "GitHub Dashboard",
                        url = "https://github.com",
                        nick = "gh",
                        desc = "Code repositories"
                    ),
                    BookmarkNode.Link(
                        id = "l-kt",
                        title = "Documentación Kotlin",
                        url = "https://kotlinlang.org/docs",
                        nick = "kt",
                        desc = "Guía oficial"
                    ),
                    BookmarkNode.Link(
                        id = "l-gh-extra",
                        title = "Ghost Blog",
                        url = "https://ghost.org",
                        nick = "",
                        desc = "Publishing"
                    )
                )
            ),
            BookmarkNode.Folder(
                id = "news",
                title = "Noticias",
                children = (1..10).map { idx ->
                    BookmarkNode.Link(
                        id = "l-news-$idx",
                        title = "Noticia diaria $idx",
                        url = "https://news.example.com/$idx"
                    )
                }
            )
        )
    )

    @Test
    fun `exact nickname match ranks first above prefix title matches`() {
        val hits = DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "gh", limit = 8)
        assertTrue(hits.isNotEmpty())
        assertEquals("l-gh", hits.first().link.id)
        assertEquals("Desarrollo", hits.first().folderPath)
        assertEquals(180, hits.first().score)
    }

    @Test
    fun `search is accent-insensitive across title, folder path, and URL and respects limit`() {
        val accentHits = DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "documentacion", limit = 5)
        assertEquals(1, accentHits.size)
        assertEquals("l-kt", accentHits.first().link.id)

        val folderHits = DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "desarrollo", limit = 5)
        assertEquals(3, folderHits.size)

        val urlHits = DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "kotlinlang", limit = 5)
        assertEquals(1, urlHits.size)
        assertEquals("l-kt", urlHits.first().link.id)

        val limitedHits = DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "noticia", limit = 4)
        assertEquals(4, limitedHits.size)

        assertTrue(DrawerUnifiedSearchHelper.searchBookmarks(sampleRoot, "   ").isEmpty())
    }

    @Test
    fun `quick actions match bilingual weather and bookmarks queries`() {
        val esWeather = DrawerUnifiedSearchHelper.matchQuickActions("tiempo")
        assertEquals(listOf(Constants.QUICK_ACTION_WEATHER), esWeather.map { it.actionId })

        val enWeather = DrawerUnifiedSearchHelper.matchQuickActions("weath")
        assertEquals(listOf(Constants.QUICK_ACTION_WEATHER), enWeather.map { it.actionId })

        val esBookmarks = DrawerUnifiedSearchHelper.matchQuickActions("marcadores")
        assertEquals(listOf(Constants.QUICK_ACTION_BOOKMARKS), esBookmarks.map { it.actionId })

        val enBookmarks = DrawerUnifiedSearchHelper.matchQuickActions("bookm")
        assertEquals(listOf(Constants.QUICK_ACTION_BOOKMARKS), enBookmarks.map { it.actionId })

        // Single character queries should not trigger quick actions
        assertTrue(DrawerUnifiedSearchHelper.matchQuickActions("t").isEmpty())
        assertTrue(DrawerUnifiedSearchHelper.matchQuickActions("xyz").isEmpty())
    }

    @Test
    fun `exact substring bookmark matches outrank fuzzy matches and exclude URL subsequence noise`() {
        val root = BookmarkNode.Folder(
            id = "root",
            title = "Marcadores",
            children = listOf(
                BookmarkNode.Link(
                    id = "l_noise",
                    title = "Wikipedia Historia",
                    url = "https://es.wikipedia.org/wiki/Historia_de_Espana_Online"
                ),
                BookmarkNode.Link(
                    id = "l_fuzzy",
                    title = "Instituto de Educación Secundaria Obligatoria",
                    url = "https://example.org/normativa"
                ),
                BookmarkNode.Link(
                    id = "l_url_exact",
                    title = "El Rincón del Duende",
                    url = "http://elrincondelduendetravieso.escuelaldia.es/"
                ),
                BookmarkNode.Link(
                    id = "l_title_exact",
                    title = "IESO PINARES DE PEDRAJAS",
                    url = "https://pinares.educa.jcyl.es/"
                )
            )
        )

        val hits = DrawerUnifiedSearchHelper.searchBookmarks(root, "ieso", limit = 8)
        assertEquals(listOf("l_title_exact", "l_url_exact", "l_fuzzy"), hits.map { it.link.id })
        assertTrue(hits[0].score > hits[1].score)
        assertTrue(hits[1].score > hits[2].score)
    }
}
