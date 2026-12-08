package com.github.gezimos.inkos.data.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarksFeatureTest {

    private val sampleDashboardHtml = """
        <!doctype html>
        <html lang="es">
        <head><meta charset="utf-8"></head>
        <body>
        <script id="dashboard-config" type="application/json">
        {
          "v": 1,
          "savedAt": "2026-04-20T12:00:00Z",
          "cards": [
            { "id": "clock", "type": "clock", "data": {} },
            {
              "id": "bm1",
              "type": "bookmarks",
              "data": {
                "root": {
                  "id": "root",
                  "type": "folder",
                  "title": "Marcadores",
                  "open": true,
                  "children": [
                    {
                      "id": "f_main",
                      "type": "folder",
                      "title": "Marcadores",
                      "open": true,
                      "children": [
                        {
                          "id": "f_bridge",
                          "type": "folder",
                          "title": "PUENTE DE MANDO",
                          "open": true,
                          "children": [
                            {
                              "id": "f_webapps",
                              "type": "folder",
                              "title": "WEBAPPS",
                              "open": false,
                              "children": [
                                {
                                  "id": "l_outlook",
                                  "type": "link",
                                  "title": "OUTLOOK CORREO",
                                  "url": "https://outlook.office.com/mail/",
                                  "nick": "mail",
                                  "desc": "Correo corporativo"
                                },
                                {
                                  "id": "l_cal",
                                  "type": "link",
                                  "title": "OUTLOOK CALENDARIO",
                                  "url": "https://outlook.live.com/calendar/",
                                  "nick": "cal"
                                }
                              ]
                            },
                            {
                              "id": "f_edu",
                              "type": "folder",
                              "title": "EDUCACIÓN &amp; INVESTIGACIÓN",
                              "open": false,
                              "children": [
                                {
                                  "id": "l_docs",
                                  "type": "link",
                                  "title": "Portal de Educación",
                                  "url": "https://www.educa.jcyl.es/"
                                },
                                {
                                  "id": "l_gpt",
                                  "type": "link",
                                  "title": "ChatGPT",
                                  "url": "https://chatgpt.com/",
                                  "nick": "gpt"
                                },
                                {
                                  "id": "l_unsafe",
                                  "type": "link",
                                  "title": "Bad JS Link",
                                  "url": "javascript:alert(1)"
                                }
                              ]
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
              }
            }
          ]
        }
        </script>
        </body>
        </html>
    """.trimIndent()

    @Test
    fun parsesDashboardHtmlAndSkipsUnsafeUrls() {
        val doc = DashboardBookmarksParser.parse(sampleDashboardHtml)
        assertNotNull(doc)
        doc!!
        assertEquals("2026-04-20T12:00:00Z", doc.savedAt)
        assertEquals(4, doc.totalFolders)
        assertEquals(4, doc.totalLinks)

        val allRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = BookmarksTreeFilter.collectAllFolderIds(doc.root),
            collapsedInSearchIds = emptySet(),
            query = ""
        )
        assertTrue(allRows.any { it.node.title == "EDUCACIÓN & INVESTIGACIÓN" })
        assertFalse(allRows.any { it.node.title == "Bad JS Link" })
    }

    @Test
    fun parsesNetscapeBookmarksHtmlFallback() {
        val netscapeHtml = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <DL><p>
                <DT><H3>Trabajo</H3>
                <DL><p>
                    <DT><A HREF="https://github.com/example">GitHub Repo</A>
                    <DT><A HREF="https://docs.google.com/document">Google Docs</A>
                </DL><p>
            </DL><p>
        """.trimIndent()

        val doc = DashboardBookmarksParser.parse(netscapeHtml)
        assertNotNull(doc)
        doc!!
        assertEquals(1, doc.totalFolders)
        assertEquals(2, doc.totalLinks)
    }

    @Test
    fun validatesSafeWebUrls() {
        assertTrue(DashboardBookmarksParser.isSafeWebUrl("https://daviddoc.codefloe.page/doc_apps/index.html"))
        assertTrue(DashboardBookmarksParser.isSafeWebUrl("http://example.org/path?a=1"))
        assertFalse(DashboardBookmarksParser.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(DashboardBookmarksParser.isSafeWebUrl("file:///etc/passwd"))
        assertFalse(DashboardBookmarksParser.isSafeWebUrl("relative/path.html"))
        assertFalse(DashboardBookmarksParser.isSafeWebUrl(""))
    }

    @Test
    fun fuzzySearchPreservesContextAncestorsAndSupportsAccentsAndSubsequence() {
        val doc = DashboardBookmarksParser.parse(sampleDashboardHtml)!!

        // Substring match ("outlo") keeps ancestor folders dimmed as context ancestors
        val outlookRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "outlo"
        )
        val folderRows = outlookRows.filter { it.node is BookmarkNode.Folder }
        val linkRows = outlookRows.filter { it.node is BookmarkNode.Link }
        assertEquals(3, folderRows.size)
        assertTrue(folderRows.all { it.isContextAncestor })
        assertEquals(listOf("OUTLOOK CORREO", "OUTLOOK CALENDARIO"), linkRows.map { it.node.title })

        // Fuzzy subsequence match ("otlk") matches OUTLOOK links
        val subsequenceRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "otlk"
        )
        assertEquals(2, subsequenceRows.count { it.node is BookmarkNode.Link })

        // Diacritic-insensitive match ("educacion") matches "EDUCACIÓN & INVESTIGACIÓN"
        val accentRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "educacion"
        )
        val eduFolder = accentRows.firstOrNull { it.node.id == "f_edu" }
        assertNotNull(eduFolder)
        assertFalse(eduFolder!!.isContextAncestor)

        // Exact nickname lookup
        val nickMatch = BookmarksTreeFilter.findExactNickMatch(doc.root, "GPT")
        assertNotNull(nickMatch)
        assertEquals("ChatGPT", nickMatch!!.title)
    }

    @Test
    fun resolvesBrandGenericAndNoneIcons() {
        assertEquals("openai", BookmarkIconCatalog.resolveForLink("auto", "https://chatgpt.com/")?.id)
        assertEquals("microsoft", BookmarkIconCatalog.resolveForLink(null, "https://outlook.office.com/mail/")?.id)
        assertEquals("github", BookmarkIconCatalog.resolveForLink("auto", "https://github.com/org/repo")?.id)
        assertEquals("googledocs", BookmarkIconCatalog.resolveForLink("auto", "https://docs.google.com/document/d/1")?.id)
        assertEquals("codeberg", BookmarkIconCatalog.resolveForLink("auto", "https://daviddoc.codefloe.page/doc_apps/index.html")?.id)
        assertEquals("app", BookmarkIconCatalog.resolveForLink("auto", "https://unknown-domain.example/")?.id)
        assertEquals("star", BookmarkIconCatalog.resolveForLink("star", "https://unknown-domain.example/")?.id)
        assertNull(BookmarkIconCatalog.resolveForLink("none", "https://github.com/"))

        assertEquals("folder", BookmarkIconCatalog.resolveForFolder(null)?.id)
        assertEquals("web", BookmarkIconCatalog.resolveForFolder("web")?.id)
        assertNull(BookmarkIconCatalog.resolveForFolder("none"))
    }

    @Test
    fun parsesAttachedUserDashboardHtmlWhenPresent() {
        val candidates = listOf(
            java.io.File("public/assets/aistudio/index_37088507.html"),
            java.io.File("../public/assets/aistudio/index_37088507.html")
        )
        val fixture = candidates.firstOrNull { it.isFile } ?: return
        val doc = DashboardBookmarksParser.parse(fixture.readText(Charsets.UTF_8))
        assertNotNull(doc)
        doc!!
        assertTrue("Expected folders in user dashboard HTML", doc.totalFolders > 5)
        assertTrue("Expected links in user dashboard HTML", doc.totalLinks > 20)

        val outloRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "outlo"
        )
        assertTrue(outloRows.any { it.node is BookmarkNode.Link && it.node.title.contains("OUTLOOK", ignoreCase = true) })
        assertTrue(outloRows.any { it.node is BookmarkNode.Folder && it.isContextAncestor })

        val iesoRows = BookmarksTreeFilter.flattenTree(
            root = doc.root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "ieso"
        )
        val iesoLinks = iesoRows.mapNotNull { it.node as? BookmarkNode.Link }
        assertTrue("Expected at least one link matching 'ieso'", iesoLinks.isNotEmpty())
        assertTrue(
            "Expected exact title match 'IESO PINARES DE PEDRAJAS' first, got: ${iesoLinks.first().title}",
            iesoLinks.first().title.contains("IESO", ignoreCase = true)
        )
    }

    @Test
    fun exactSubstringMatchesRankStrictlyBeforeFuzzyAndFilterUrlNoise() {
        val root = BookmarkNode.Folder(
            id = "root",
            title = "Marcadores",
            children = listOf(
                BookmarkNode.Folder(
                    id = "f_noise",
                    title = "General",
                    children = listOf(
                        // Scattered i..e..s..o inside URL and mid-word title must NOT match
                        BookmarkNode.Link(
                            id = "l_noise_url",
                            title = "Wikipedia Historia",
                            url = "https://es.wikipedia.org/wiki/Historia_de_Espana_Online",
                            desc = "Informacion general sobre el mundo"
                        ),
                        // Tight word-initial acronym match: should match, but strictly BELOW exact matches
                        BookmarkNode.Link(
                            id = "l_acronym",
                            title = "Instituto de Educación Secundaria Obligatoria",
                            url = "https://example.org/normativa"
                        )
                    )
                ),
                BookmarkNode.Folder(
                    id = "f_blogs",
                    title = "Blogs",
                    children = listOf(
                        // Contiguous substring in URL ("travieso"): exact tier, below exact title match
                        BookmarkNode.Link(
                            id = "l_url_sub",
                            title = "El Rincón del Duende",
                            url = "http://elrincondelduendetravieso.escuelaldia.es/"
                        )
                    )
                ),
                BookmarkNode.Folder(
                    id = "f_centros",
                    title = "Centros",
                    children = listOf(
                        // Exact word match in title (placed LAST in the file) must bubble to #1
                        BookmarkNode.Link(
                            id = "l_exact_ieso",
                            title = "🔗 💜 IESO PINARES DE PEDRAJAS",
                            url = "https://pinares.educa.jcyl.es/"
                        )
                    )
                )
            )
        )

        val rows = BookmarksTreeFilter.flattenTree(
            root = root,
            expandedIds = emptySet(),
            collapsedInSearchIds = emptySet(),
            query = "ieso"
        )
        val linkIds = rows.mapNotNull { (it.node as? BookmarkNode.Link)?.id }
        val folderIds = rows.mapNotNull { (it.node as? BookmarkNode.Folder)?.id }

        assertFalse("Scattered URL/mid-word noise should be excluded", "l_noise_url" in linkIds)
        assertEquals(listOf("l_exact_ieso", "l_url_sub", "l_acronym"), linkIds)
        assertEquals(listOf("f_centros", "f_blogs", "f_noise"), folderIds)
    }
}
