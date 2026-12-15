package dev.kiritoxd.miaopu.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HupuForumAdapterTest {
    @Test
    fun `next data extraction reads embedded json block`() {
        val html = "<html><head><script id=\"__NEXT_DATA__\" type=\"application/json\">{\"props\":{}}</script></head></html>"
        assertEquals("{\"props\":{}}", forumNextData(html))
    }

    @Test
    fun `catalog parser keeps server category and topic order`() {
        val categories = parseForumCategories(CATALOG_JSON)

        assertEquals(listOf("热门", "步行街"), categories.map { it.name })
        val hot = categories.first().topics
        assertEquals(listOf(1L, 88L), hot.map { it.id })
        assertEquals("步行街主干道", hot.first().name)
        assertEquals("90.8万", hot.first().memberCount)
        assertEquals("https://i1.hoopchina.com.cn/logo.png", hot.first().logoUrl)
        // Legacy HTTP logo URLs are upgraded like team logos.
        assertEquals("https://i11.hoopchina.com.cn/kog.png", hot.last().logoUrl)
    }

    @Test
    fun `thread page parser maps list fields and cursor`() {
        val page = parseForumThreadPage(THREAD_PAGE_JSON)

        assertEquals("恋爱区", page.topicName)
        assertEquals(1797302699L, page.nextCursor)
        assertEquals(2, page.threads.size)
        val thread = page.threads.first()
        assertEquals(644230084L, thread.tid)
        assertEquals("有一说一，好利来女生颜值是真高啊！", thread.title)
        assertEquals("唐怀瑟发球", thread.author)
        assertEquals(224, thread.replies)
        assertEquals(1004, thread.recommends)
        assertEquals("刚刚", thread.time)
        assertTrue(thread.isVideo)
    }

    @Test
    fun `zero cursor means no more pages`() {
        val json = THREAD_PAGE_JSON.replace("\"nextCursor\":1797302699", "\"nextCursor\":0")
        assertNull(parseForumThreadPage(json).nextCursor)
    }

    @Test
    fun `merge keeps first occurrence and drops repeated tids`() {
        val existing = listOf(forumThread(1), forumThread(2))
        val incoming = listOf(forumThread(2), forumThread(3))

        assertEquals(listOf(1L, 2L, 3L), mergeForumThreads(existing, incoming).map { it.tid })
        assertEquals(existing, mergeForumThreads(existing, emptyList()))
    }

    @Test
    fun `hidden topics are dropped and empty categories disappear`() {
        val categories = parseForumCategories(CATALOG_JSON)

        val filtered = categories.filterHiddenTopics(setOf(1L, 88L))
        assertEquals(listOf("步行街"), filtered.map { it.name })
        assertEquals(listOf(6L), filtered.single().topics.map { it.id })
        assertEquals(categories, categories.filterHiddenTopics(emptySet()))
    }

    @Test
    fun `reading params round trip and script clamps values`() {
        val url = HupuUrls.withReadingParams(HupuUrls.forumThreadUrl(1), 18, 2.0f)
        assertEquals("https://m.hupu.com/bbs/1.html?mfs=18&mls=2.0", url)
        // 重复应用不叠加参数。
        assertEquals(url, HupuUrls.withReadingParams(url, 18, 2.0f))
        val script = forumReadingScript(url)
        assertTrue(script!!.contains("'18px'"))
        assertTrue(script.contains("'2.0'"))
        assertNull(forumReadingScript(HupuUrls.forumThreadUrl(1)))
        assertTrue(forumReadingScript("https://m.hupu.com/bbs/1.html?mfs=99&mls=9")!!.contains("'22px'"))
    }

    @Test
    fun `forum urls target server rendered pages`() {
        assertEquals("https://m.hupu.com/zone", HupuUrls.forumZoneUrl())
        assertEquals("https://m.hupu.com/zone/6", HupuUrls.forumZoneUrl(6))
        assertEquals("https://m.hupu.com/zone/6?cursor=123", HupuUrls.forumZoneUrl(6, 123))
        assertEquals("https://m.hupu.com/bbs/644634336.html", HupuUrls.forumThreadUrl(644634336))
        assertTrue(HupuUrls.isTrustedWebUrl(HupuUrls.forumThreadUrl(1)))
    }

    private fun forumThread(tid: Long) = ForumThread(tid, "t$tid", "author", 0, 0, "刚刚", false)

    private companion object {
        val CATALOG_JSON = """
            {"props":{"pageProps":{"data":[
                {"categoryId":0,"name":"热门","topicList":[
                    {"topicId":1,"topicName":"步行街主干道","cateId":1,"topicLogo":"https://i1.hoopchina.com.cn/logo.png","count":"90.8万"},
                    {"topicId":88,"topicName":"王者荣耀","cateId":7,"topicLogo":"http://i11.hoopchina.com.cn/kog.png","count":"1.0万"},
                    {"topicId":0,"topicName":"无效板块"}
                ]},
                {"categoryId":1,"name":"步行街","topicList":[
                    {"topicId":6,"topicName":"恋爱区","cateId":1,"count":"23.2万"}
                ]},
                {"categoryId":12,"name":"站务管理","topicList":[]}
            ]}}}
        """.trimIndent()

        val THREAD_PAGE_JSON = """
            {"props":{"pageProps":{
                "zoneData":{"topicId":6,"name":"恋爱区","count":232447},
                "postList":{"count":1000,"nextCursor":1797302699,"topicThreads":[
                    {"tid":644230084,"title":"有一说一，好利来女生颜值是真高啊！","type":"3","replies":224,
                     "username":"唐怀瑟发球","recommendNum":1004,"time":"刚刚","isVideo":true,"isVote":false,
                     "url":"https://m.hupu.com/bbs/644230084.html"},
                    {"tid":644634336,"title":"想听有经历的大哥分享下这种是不是后期都会离啊","type":"0","replies":11,
                     "username":"打篮球没出息","recommendNum":0,"time":"刚刚","isVideo":false,"isVote":false,
                     "url":"https://m.hupu.com/bbs/644634336.html"}
                ]}
            }}}
        """.trimIndent()
    }
}