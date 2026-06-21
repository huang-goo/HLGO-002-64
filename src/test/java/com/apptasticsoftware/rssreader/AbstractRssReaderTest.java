package com.apptasticsoftware.rssreader;

import com.apptasticsoftware.rssreader.filter.FeedFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SuppressWarnings({"java:S5738", "unchecked"})
@DisplayName("AbstractRssReader 核心解析流程测试")
class AbstractRssReaderTest {

    private HttpResponse<InputStream> mockResponse(String content) {
        HttpResponse<InputStream> response = Mockito.mock(HttpResponse.class);
        when(response.uri()).thenReturn(URI.create("https://www.example.com/feed"));
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(new ByteArrayInputStream(content.getBytes()));
        HttpHeaders headers = HttpHeaders.of(new HashMap<>(), (a, b) -> true);
        when(response.headers()).thenReturn(headers);
        return response;
    }

    private RssReader createMockedReader(String xmlContent) throws Exception {
        HttpClient httpClient = Mockito.mock(HttpClient.class);
        HttpResponse<InputStream> response = mockResponse(xmlContent);
        when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(CompletableFuture.completedFuture(response));
        return new RssReader(httpClient);
    }

    @Nested
    @DisplayName("正常 RSS 2.0 解析")
    class NormalRss20Test {

        private static final String RSS_20_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<rss version=\"2.0\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                "    <channel>\n" +
                "        <title>Tech News Daily</title>\n" +
                "        <link>https://technews.example.com/</link>\n" +
                "        <description>Latest technology news and updates</description>\n" +
                "        <language>en-US</language>\n" +
                "        <copyright>Copyright 2024 Tech News Daily</copyright>\n" +
                "        <generator>WordPress 6.5</generator>\n" +
                "        <ttl>60</ttl>\n" +
                "        <pubDate>Mon, 15 Jul 2024 10:30:00 +0000</pubDate>\n" +
                "        <lastBuildDate>Mon, 15 Jul 2024 11:00:00 +0000</lastBuildDate>\n" +
                "        <managingEditor>editor@example.com (John Editor)</managingEditor>\n" +
                "        <webMaster>webmaster@example.com (Jane Web)</webMaster>\n" +
                "        <docs>https://www.rssboard.org/rss-specification</docs>\n" +
                "        <rating>(PICS-1.1 \"http://www.classify.org/safesurf/\" 1 r (SS~~000 1))</rating>\n" +
                "        <category>Technology</category>\n" +
                "        <category>News</category>\n" +
                "        <image>\n" +
                "            <url>https://technews.example.com/logo.png</url>\n" +
                "            <title>Tech News Daily</title>\n" +
                "            <link>https://technews.example.com/</link>\n" +
                "            <width>144</width>\n" +
                "            <height>400</height>\n" +
                "            <description>Tech News Daily Logo</description>\n" +
                "        </image>\n" +
                "        <item>\n" +
                "            <title>AI Breakthrough: New Model Achieves Human-Level Reasoning</title>\n" +
                "            <link>https://technews.example.com/ai-breakthrough</link>\n" +
                "            <description>Scientists announce a major breakthrough in artificial intelligence...</description>\n" +
                "            <author>alice@example.com (Alice Researcher)</author>\n" +
                "            <category>AI</category>\n" +
                "            <category>Research</category>\n" +
                "            <guid isPermaLink=\"false\">ai-breakthrough-2024</guid>\n" +
                "            <pubDate>Mon, 15 Jul 2024 09:00:00 +0000</pubDate>\n" +
                "            <comments>https://technews.example.com/ai-breakthrough#comments</comments>\n" +
                "            <enclosure url=\"https://technews.example.com/podcast/ai.mp3\" length=\"12345678\" type=\"audio/mpeg\" />\n" +
                "        </item>\n" +
                "        <item>\n" +
                "            <title>New Smartphone Features Revolutionary Display</title>\n" +
                "            <description>A new smartphone with a foldable display hits the market...</description>\n" +
                "            <link>https://technews.example.com/new-smartphone</link>\n" +
                "            <guid>https://technews.example.com/new-smartphone</guid>\n" +
                "            <pubDate>Sun, 14 Jul 2024 15:30:00 +0000</pubDate>\n" +
                "            <category>Mobile</category>\n" +
                "        </item>\n" +
                "    </channel>\n" +
                "</rss>";

        @Test
        @DisplayName("应正确解析 RSS 2.0 Channel 字段")
        void shouldParseRss20ChannelFields() throws Exception {
            RssReader reader = createMockedReader(RSS_20_XML);

            List<Item> items = reader.read("https://www.example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(2);

            Channel channel = items.get(0).getChannel();
            assertThat(channel).isNotNull();
            assertThat(channel.getTitle()).isEqualTo("Tech News Daily");
            assertThat(channel.getLink()).isEqualTo("https://technews.example.com/");
            assertThat(channel.getDescription()).isEqualTo("Latest technology news and updates");
            assertThat(channel.getLanguage()).hasValue("en-US");
            assertThat(channel.getCopyright()).hasValue("Copyright 2024 Tech News Daily");
            assertThat(channel.getGenerator()).hasValue("WordPress 6.5");
            assertThat(channel.getTtl()).hasValue("60");
            assertThat(channel.getPubDate()).hasValue("Mon, 15 Jul 2024 10:30:00 +0000");
            assertThat(channel.getLastBuildDate()).hasValue("Mon, 15 Jul 2024 11:00:00 +0000");
            assertThat(channel.getManagingEditor()).hasValue("editor@example.com (John Editor)");
            assertThat(channel.getWebMaster()).hasValue("webmaster@example.com (Jane Web)");
            assertThat(channel.getDocs()).isEqualTo("https://www.rssboard.org/rss-specification");
            assertThat(channel.getRating()).isEqualTo("(PICS-1.1 \"http://www.classify.org/safesurf/\" 1 r (SS~~000 1))");
            assertThat(channel.getCategories()).containsExactly("Technology", "News");
        }

        @Test
        @DisplayName("应正确解析 RSS 2.0 Item 字段")
        void shouldParseRss20ItemFields() throws Exception {
            RssReader reader = createMockedReader(RSS_20_XML);

            List<Item> items = reader.read("https://www.example.com/feed")
                    .collect(Collectors.toList());

            Item item1 = items.get(0);
            assertThat(item1.getTitle()).hasValue("AI Breakthrough: New Model Achieves Human-Level Reasoning");
            assertThat(item1.getLink()).hasValue("https://technews.example.com/ai-breakthrough");
            assertThat(item1.getDescription()).hasValue("Scientists announce a major breakthrough in artificial intelligence...");
            assertThat(item1.getAuthor()).hasValue("alice@example.com (Alice Researcher)");
            assertThat(item1.getGuid()).hasValue("ai-breakthrough-2024");
            assertThat(item1.getIsPermaLink()).hasValue(false);
            assertThat(item1.getPubDate()).hasValue("Mon, 15 Jul 2024 09:00:00 +0000");
            assertThat(item1.getComments()).hasValue("https://technews.example.com/ai-breakthrough#comments");
            assertThat(item1.getCategories()).containsExactly("AI", "Research");

            assertThat(item1.getEnclosures()).hasSize(1);
            Enclosure enclosure = item1.getEnclosures().get(0);
            assertThat(enclosure.getUrl()).isEqualTo("https://technews.example.com/podcast/ai.mp3");
            assertThat(enclosure.getType()).isEqualTo("audio/mpeg");
            assertThat(enclosure.getLength()).hasValue(12345678L);

            Item item2 = items.get(1);
            assertThat(item2.getTitle()).hasValue("New Smartphone Features Revolutionary Display");
            assertThat(item2.getLink()).hasValue("https://technews.example.com/new-smartphone");
            assertThat(item2.getGuid()).hasValue("https://technews.example.com/new-smartphone");
            assertThat(item2.getIsPermaLink()).isEmpty();
            assertThat(item2.getCategories()).containsExactly("Mobile");
        }

        @Test
        @DisplayName("应正确解析 RSS 2.0 Image 字段")
        void shouldParseRss20ImageFields() throws Exception {
            RssReader reader = createMockedReader(RSS_20_XML);

            List<Item> items = reader.read("https://www.example.com/feed")
                    .collect(Collectors.toList());

            Channel channel = items.get(0).getChannel();
            assertThat(channel.getImage()).isPresent();

            Image image = channel.getImage().get();
            assertThat(image.getUrl()).isEqualTo("https://technews.example.com/logo.png");
            assertThat(image.getTitle()).isEqualTo("Tech News Daily");
            assertThat(image.getLink()).isEqualTo("https://technews.example.com/");
            assertThat(image.getDescription()).hasValue("Tech News Daily Logo");
            assertThat(image.getWidth()).hasValue(144);
            assertThat(image.getHeight()).hasValue(400);
        }
    }

    @Nested
    @DisplayName("Atom 解析")
    class AtomFeedTest {

        private static final String ATOM_XML = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<feed xmlns=\"http://www.w3.org/2005/Atom\" xml:lang=\"en\">\n" +
                "    <title type=\"text\">Atom Feed Example</title>\n" +
                "    <subtitle type=\"html\">\n" +
                "        A &lt;em&gt;sample&lt;/em&gt; Atom feed for testing\n" +
                "    </subtitle>\n" +
                "    <link rel=\"alternate\" type=\"text/html\" href=\"https://atom.example.com/\"/>\n" +
                "    <link rel=\"self\" type=\"application/atom+xml\" href=\"https://atom.example.com/feed.atom\"/>\n" +
                "    <icon>https://atom.example.com/icon.png</icon>\n" +
                "    <id>tag:example.com,2024:feed</id>\n" +
                "    <updated>2024-07-15T12:00:00Z</updated>\n" +
                "    <published>2024-01-01T00:00:00Z</published>\n" +
                "    <rights>Copyright (c) 2024, Atom Example</rights>\n" +
                "    <generator uri=\"https://www.example.com/generator\" version=\"2.0\">\n" +
                "        Example Generator\n" +
                "    </generator>\n" +
                "    <author>\n" +
                "        <name>Atom Admin</name>\n" +
                "        <email>admin@atom.example.com</email>\n" +
                "    </author>\n" +
                "    <category term=\"Technology\"/>\n" +
                "    <category term=\"News\"/>\n" +
                "    <entry>\n" +
                "        <title>First Atom Entry</title>\n" +
                "        <link rel=\"alternate\" type=\"text/html\" href=\"https://atom.example.com/first-entry\"/>\n" +
                "        <id>tag:example.com,2024:first-entry</id>\n" +
                "        <updated>2024-07-15T10:30:00Z</updated>\n" +
                "        <published>2024-07-15T09:00:00Z</published>\n" +
                "        <summary>This is a summary of the first atom entry...</summary>\n" +
                "        <author>\n" +
                "            <name>Bob Writer</name>\n" +
                "        </author>\n" +
                "        <content type=\"xhtml\">\n" +
                "            <div xmlns=\"http://www.w3.org/1999/xhtml\">\n" +
                "                <p>This is the <b>full content</b> of the entry.</p>\n" +
                "            </div>\n" +
                "        </content>\n" +
                "        <category term=\"Programming\"/>\n" +
                "        <category term=\"Java\"/>\n" +
                "    </entry>\n" +
                "    <entry>\n" +
                "        <title>Second Atom Entry</title>\n" +
                "        <link href=\"https://atom.example.com/second-entry\"/>\n" +
                "        <id>tag:example.com,2024:second-entry</id>\n" +
                "        <updated>2024-07-14T14:00:00Z</updated>\n" +
                "        <summary>Summary of the second entry</summary>\n" +
                "    </entry>\n" +
                "</feed>";

        @Test
        @DisplayName("应正确解析 Atom Feed Channel 字段")
        void shouldParseAtomChannelFields() throws Exception {
            RssReader reader = createMockedReader(ATOM_XML);

            List<Item> items = reader.read("https://atom.example.com/feed.atom")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(2);

            Channel channel = items.get(0).getChannel();
            assertThat(channel).isNotNull();
            assertThat(channel.getTitle()).isEqualTo("Atom Feed Example");
            assertThat(channel.getDescription()).isEqualTo("A <em>sample</em> Atom feed for testing");
            assertThat(channel.getLink()).isEqualTo("https://atom.example.com/feed.atom");
            assertThat(channel.getLanguage()).hasValue("en");
            assertThat(channel.getCopyright()).hasValue("Copyright (c) 2024, Atom Example");
            assertThat(channel.getPubDate()).hasValue("2024-01-01T00:00:00Z");
            assertThat(channel.getLastBuildDate()).hasValue("2024-07-15T12:00:00Z");
            assertThat(channel.getManagingEditor()).hasValue("Atom Admin");
            assertThat(channel.getCategories()).containsExactly("Technology", "News");
        }

        @Test
        @DisplayName("应正确解析 Atom Feed Image (icon) 字段")
        void shouldParseAtomImageFields() throws Exception {
            RssReader reader = createMockedReader(ATOM_XML);

            List<Item> items = reader.read("https://atom.example.com/feed.atom")
                    .collect(Collectors.toList());

            Channel channel = items.get(0).getChannel();
            assertThat(channel.getImage()).isPresent();
            assertThat(channel.getImage().get().getUrl()).isEqualTo("https://atom.example.com/icon.png");
        }

        @Test
        @DisplayName("应正确解析 Atom Entry 字段")
        void shouldParseAtomEntryFields() throws Exception {
            RssReader reader = createMockedReader(ATOM_XML);

            List<Item> items = reader.read("https://atom.example.com/feed.atom")
                    .collect(Collectors.toList());

            Item item1 = items.get(0);
            assertThat(item1.getTitle()).hasValue("First Atom Entry");
            assertThat(item1.getLink()).hasValue("https://atom.example.com/first-entry");
            assertThat(item1.getGuid()).hasValue("tag:example.com,2024:first-entry");
            assertThat(item1.getDescription()).hasValue("This is a summary of the first atom entry...");
            assertThat(item1.getContent()).isPresent();
            assertThat(item1.getPubDate()).hasValue("2024-07-15T09:00:00Z");
            assertThat(item1.getUpdated()).hasValue("2024-07-15T10:30:00Z");
            assertThat(item1.getAuthor()).hasValue("Bob Writer");
            assertThat(item1.getCategories()).containsExactly("Programming", "Java");

            Item item2 = items.get(1);
            assertThat(item2.getTitle()).hasValue("Second Atom Entry");
            assertThat(item2.getLink()).hasValue("https://atom.example.com/second-entry");
            assertThat(item2.getGuid()).hasValue("tag:example.com,2024:second-entry");
            assertThat(item2.getDescription()).hasValue("Summary of the second entry");
            assertThat(item2.getUpdated()).hasValue("2024-07-14T14:00:00Z");
        }
    }

    @Nested
    @DisplayName("CDATA 解析")
    class CdataTest {

        private static final String CDATA_XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<rss version=\"2.0\">\n" +
                "    <channel>\n" +
                "        <title><![CDATA[News & Updates <with> special & characters]]></title>\n" +
                "        <link>https://cdata.example.com/</link>\n" +
                "        <description><![CDATA[<p>This is a <strong>description</strong> with HTML tags & special chars: < > & \" '</p>]]></description>\n" +
                "        <item>\n" +
                "            <title><![CDATA[Article with <HTML> in title & special chars]]></title>\n" +
                "            <link>https://cdata.example.com/article1</link>\n" +
                "            <description><![CDATA[<div class=\"content\">\n" +
                "                <h2>Article Heading</h2>\n" +
                "                <p>Paragraph with <b>bold</b> & <i>italic</i> text.</p>\n" +
                "                <ul>\n" +
                "                    <li>Item 1 &amp; more</li>\n" +
                "                    <li>Item 2 < 3</li>\n" +
                "                </ul>\n" +
                "            </div>]]></description>\n" +
                "            <content:encoded xmlns:content=\"http://purl.org/rss/1.0/modules/content/\"><![CDATA[\n" +
                "                <p>Full article content with <em>HTML</em> markup.</p>\n" +
                "                <p>More content here with 5 > 3 & 2 < 4.</p>\n" +
                "            ]]></content:encoded>\n" +
                "            <category><![CDATA[Tech & Stuff]]></category>\n" +
                "            <category><![CDATA[Java <3]]></category>\n" +
                "            <guid isPermaLink=\"false\"><![CDATA[guid-with-<special>-chars]]></guid>\n" +
                "            <pubDate><![CDATA[Mon, 15 Jul 2024 09:00:00 +0000]]></pubDate>\n" +
                "            <author><![CDATA[writer@example.com (John <Author> Doe)]]></author>\n" +
                "        </item>\n" +
                "    </channel>\n" +
                "</rss>";

        @Test
        @DisplayName("应正确解析含 CDATA 的 Channel 字段")
        void shouldParseChannelWithCdata() throws Exception {
            RssReader reader = createMockedReader(CDATA_XML);

            List<Item> items = reader.read("https://cdata.example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);

            Channel channel = items.get(0).getChannel();
            assertThat(channel.getTitle()).isEqualTo("News & Updates <with> special & characters");
            assertThat(channel.getDescription()).isEqualTo("<p>This is a <strong>description</strong> with HTML tags & special chars: < > & \" '</p>");
            assertThat(channel.getLink()).isEqualTo("https://cdata.example.com/");
        }

        @Test
        @DisplayName("应正确解析含 CDATA 的 Item 字段")
        void shouldParseItemWithCdata() throws Exception {
            RssReader reader = createMockedReader(CDATA_XML);

            List<Item> items = reader.read("https://cdata.example.com/feed")
                    .collect(Collectors.toList());

            Item item = items.get(0);
            assertThat(item.getTitle()).hasValue("Article with <HTML> in title & special chars");
            assertThat(item.getDescription()).isPresent();
            assertThat(item.getDescription().get()).contains("<div class=\"content\">");
            assertThat(item.getDescription().get()).contains("<h2>Article Heading</h2>");
            assertThat(item.getDescription().get()).contains("Item 1 &amp; more");
            assertThat(item.getContent()).isPresent();
            assertThat(item.getContent().get()).contains("Full article content with <em>HTML</em> markup.");
            assertThat(item.getContent().get()).contains("More content here with 5 > 3 & 2 < 4.");
            assertThat(item.getGuid()).hasValue("guid-with-<special>-chars");
            assertThat(item.getPubDate()).hasValue("Mon, 15 Jul 2024 09:00:00 +0000");
            assertThat(item.getAuthor()).hasValue("writer@example.com (John <Author> Doe)");
            assertThat(item.getCategories()).containsExactly("Tech & Stuff", "Java <3");
        }
    }

    @Nested
    @DisplayName("非法 XML 字符处理")
    class InvalidXmlCharacterTest {

        @Test
        @DisplayName("处理前导空白字符的 XML 应正常解析")
        void shouldHandleLeadingWhitespace() throws Exception {
            String xml = "   \n\t  <?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Whitespace Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>Feed with leading whitespace</description>\n" +
                    "        <item>\n" +
                    "            <title>Item with leading whitespace</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>Description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getTitle()).isEqualTo("Whitespace Feed");
            assertThat(channel.getDescription()).isEqualTo("Feed with leading whitespace");
        }

        @Test
        @DisplayName("空响应应返回空列表")
        void shouldReturnEmptyForEmptyResponse() throws Exception {
            RssReader reader = createMockedReader("");

            long count = reader.read("https://example.com/feed").count();
            assertThat(count).isEqualTo(0);
        }

        @Test
        @DisplayName("格式错误的 XML 应返回空列表")
        void shouldHandleMalformedXml() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Bad XML</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <item>\n" +
                    "            <title>Unclosed tag</titl>\n" +
                    "            <description>Description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);

            long count = reader.read("https://example.com/feed").count();
            assertThat(count).isEqualTo(0);
        }

        @Test
        @DisplayName("通过 InputStream 读取 RSS 应正确解析")
        void shouldReadFromInputStream() throws IOException {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>InputStream Test</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>Testing input stream read</description>\n" +
                    "        <item>\n" +
                    "            <title>Test Item</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>Test description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            InputStream is = new ByteArrayInputStream(xml.getBytes());

            RssReader reader = new RssReader();
            List<Item> items = reader.read(is).collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Item item = items.get(0);
            assertThat(item.getTitle()).hasValue("Test Item");
            assertThat(item.getDescription()).hasValue("Test description");
            assertThat(item.getChannel().getTitle()).isEqualTo("InputStream Test");
        }
    }

    @Nested
    @DisplayName("HTTP 响应处理")
    class HttpResponseTest {

        @Test
        @DisplayName("HTTP 404 错误应抛出 IOException")
        void shouldThrowIOExceptionFor404() throws Exception {
            HttpResponse<InputStream> response = Mockito.mock(HttpResponse.class);
            when(response.uri()).thenReturn(URI.create("https://example.com/notfound"));
            when(response.statusCode()).thenReturn(404);
            when(response.body()).thenReturn(new ByteArrayInputStream(new byte[0]));
            HttpHeaders headers = HttpHeaders.of(new HashMap<>(), (a, b) -> true);
            when(response.headers()).thenReturn(headers);

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(response));

            RssReader reader = new RssReader(httpClient);

            org.junit.jupiter.api.Assertions.assertThrows(IOException.class, () -> {
                reader.read("https://example.com/notfound").count();
            });
        }

        @Test
        @DisplayName("HTTP 500 错误应抛出 IOException")
        void shouldThrowIOExceptionFor500() throws Exception {
            HttpResponse<InputStream> response = Mockito.mock(HttpResponse.class);
            when(response.uri()).thenReturn(URI.create("https://example.com/error"));
            when(response.statusCode()).thenReturn(500);
            when(response.body()).thenReturn(new ByteArrayInputStream(new byte[0]));
            HttpHeaders headers = HttpHeaders.of(new HashMap<>(), (a, b) -> true);
            when(response.headers()).thenReturn(headers);

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(response));

            RssReader reader = new RssReader(httpClient);

            org.junit.jupiter.api.Assertions.assertThrows(IOException.class, () -> {
                reader.read("https://example.com/error").count();
            });
        }

        @Test
        @DisplayName("GZIP 编码响应应正确解析")
        void shouldParseGzipEncodedResponse() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>GZIP Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>GZIP encoded feed</description>\n" +
                    "        <item>\n" +
                    "            <title>GZIP Item</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>GZIP item description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            byte[] gzipBytes = gzipCompress(xml);

            HttpResponse<InputStream> response = Mockito.mock(HttpResponse.class);
            when(response.uri()).thenReturn(URI.create("https://example.com/feed"));
            when(response.statusCode()).thenReturn(200);
            when(response.body()).thenReturn(new ByteArrayInputStream(gzipBytes));
            Map<String, List<String>> headerMap = new HashMap<>();
            headerMap.put("Content-Encoding", List.of("gzip"));
            HttpHeaders headers = HttpHeaders.of(headerMap, (a, b) -> true);
            when(response.headers()).thenReturn(headers);

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(response));

            RssReader reader = new RssReader(httpClient);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getTitle()).hasValue("GZIP Item");
            assertThat(items.get(0).getChannel().getTitle()).isEqualTo("GZIP Feed");
        }

        private byte[] gzipCompress(String data) throws IOException {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            try (GZIPOutputStream gzipOut = new GZIPOutputStream(baos)) {
                gzipOut.write(data.getBytes());
            }
            return baos.toByteArray();
        }
    }

    @Nested
    @DisplayName("多种读取方式")
    class ReadMethodsTest {

        @Test
        @DisplayName("读取原始 XML 字符串内容应正确解析")
        void shouldReadRawXmlString() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Raw XML Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>Raw XML string content</description>\n" +
                    "        <item>\n" +
                    "            <title>Raw Item</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>Raw item description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = new RssReader();
            List<Item> items = reader.read(xml).collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getTitle()).hasValue("Raw Item");
            assertThat(items.get(0).getChannel().getTitle()).isEqualTo("Raw XML Feed");
        }

        @Test
        @DisplayName("读取多个 URL 应合并所有 item")
        void shouldReadMultipleUrls() throws Exception {
            String xml1 = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Feed 1</title>\n" +
                    "        <link>https://feed1.example.com/</link>\n" +
                    "        <description>First feed</description>\n" +
                    "        <item>\n" +
                    "            <title>Item 1</title>\n" +
                    "            <link>https://feed1.example.com/item1</link>\n" +
                    "            <description>Item from feed 1</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            String xml2 = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Feed 2</title>\n" +
                    "        <link>https://feed2.example.com/</link>\n" +
                    "        <description>Second feed</description>\n" +
                    "        <item>\n" +
                    "            <title>Item 2</title>\n" +
                    "            <link>https://feed2.example.com/item2</link>\n" +
                    "            <description>Item from feed 2</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            HttpResponse<InputStream> response1 = mockResponse(xml1);
            HttpResponse<InputStream> response2 = mockResponse(xml2);

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(response1))
                    .thenReturn(CompletableFuture.completedFuture(response2));

            RssReader reader = new RssReader(httpClient);
            List<Item> items = reader.read(List.of(
                    "https://feed1.example.com/feed",
                    "https://feed2.example.com/feed"
            )).collect(Collectors.toList());

            assertThat(items).hasSize(2);
        }
    }

    @Nested
    @DisplayName("配置项与扩展字段")
    class ConfigurationAndExtendedFieldsTest {

        @Test
        @DisplayName("设置 User-Agent 应在请求头中生效")
        void shouldSetUserAgent() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Test</title>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            HttpResponse<InputStream> response = mockResponse(xml);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenAnswer(invocation -> {
                        HttpRequest request = invocation.getArgument(0);
                        assertThat(request.headers().firstValue("User-Agent")).hasValue("TestAgent/1.0");
                        return CompletableFuture.completedFuture(response);
                    });

            RssReader reader = new RssReader(httpClient);
            reader.setUserAgent("TestAgent/1.0");

            reader.read("https://example.com/feed").count();
        }

        @Test
        @DisplayName("设置自定义请求头应生效")
        void shouldSetCustomHeaders() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Test</title>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            HttpResponse<InputStream> response = mockResponse(xml);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenAnswer(invocation -> {
                        HttpRequest request = invocation.getArgument(0);
                        assertThat(request.headers().firstValue("Authorization")).hasValue("Bearer token123");
                        assertThat(request.headers().firstValue("Accept")).hasValue("application/rss+xml");
                        return CompletableFuture.completedFuture(response);
                    });

            RssReader reader = new RssReader(httpClient);
            reader.addHeader("Authorization", "Bearer token123");
            reader.addHeader("Accept", "application/rss+xml");

            reader.read("https://example.com/feed").count();
        }

        @Test
        @DisplayName("解析 TTL、generator、skipHours、skipDays 等扩展字段")
        void shouldParseExtendedChannelFields() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Extended Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>Feed with extended fields</description>\n" +
                    "        <language>en-us</language>\n" +
                    "        <copyright>Copyright 2024</copyright>\n" +
                    "        <managingEditor>editor@example.com (Editor)</managingEditor>\n" +
                    "        <webMaster>webmaster@example.com (Webmaster)</webMaster>\n" +
                    "        <pubDate>Mon, 15 Jul 2024 10:00:00 +0000</pubDate>\n" +
                    "        <lastBuildDate>Mon, 15 Jul 2024 11:00:00 +0000</lastBuildDate>\n" +
                    "        <generator>WordPress 6.0</generator>\n" +
                    "        <ttl>60</ttl>\n" +
                    "        <category>Technology</category>\n" +
                    "        <category>News</category>\n" +
                    "        <skipHours>\n" +
                    "            <hour>0</hour>\n" +
                    "            <hour>1</hour>\n" +
                    "        </skipHours>\n" +
                    "        <skipDays>\n" +
                    "            <day>Sunday</day>\n" +
                    "            <day>Saturday</day>\n" +
                    "        </skipDays>\n" +
                    "        <image>\n" +
                    "            <url>https://example.com/image.png</url>\n" +
                    "            <title>Example Image</title>\n" +
                    "            <link>https://example.com/</link>\n" +
                    "            <width>144</width>\n" +
                    "            <height>400</height>\n" +
                    "            <description>Feed image description</description>\n" +
                    "        </image>\n" +
                    "        <item>\n" +
                    "            <title>Test Item</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>Description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getGenerator()).hasValue("WordPress 6.0");
            assertThat(channel.getTtl()).hasValue("60");
            assertThat(channel.getWebMaster()).hasValue("webmaster@example.com (Webmaster)");
            assertThat(channel.getSkipHours()).containsExactly(0, 1);
            assertThat(channel.getSkipDays()).containsExactly("Sunday", "Saturday");
            assertThat(channel.getImage()).isPresent();
            assertThat(channel.getImage().get().getWidth()).hasValue(144);
            assertThat(channel.getImage().get().getHeight()).hasValue(400);
            assertThat(channel.getImage().get().getDescription()).hasValue("Feed image description");
        }

        @Test
        @DisplayName("解析 Item 的 guid、author、comments 等字段")
        void shouldParseExtendedItemFields() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Test Feed</title>\n" +
                    "        <item>\n" +
                    "            <title>Extended Item</title>\n" +
                    "            <link>https://example.com/item</link>\n" +
                    "            <description>Item description</description>\n" +
                    "            <author>author@example.com (Author Name)</author>\n" +
                    "            <guid isPermaLink=\"false\">unique-id-12345</guid>\n" +
                    "            <comments>https://example.com/item#comments</comments>\n" +
                    "            <pubDate>Mon, 15 Jul 2024 12:00:00 +0000</pubDate>\n" +
                    "            <category>Java</category>\n" +
                    "            <category>Programming</category>\n" +
                    "            <enclosure url=\"https://example.com/audio.mp3\" length=\"12345\" type=\"audio/mpeg\"/>\n" +
                    "            <source url=\"https://source.example.com/feed\">Source Feed</source>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Item item = items.get(0);
            assertThat(item.getAuthor()).hasValue("author@example.com (Author Name)");
            assertThat(item.getGuid()).hasValue("unique-id-12345");
            assertThat(item.getIsPermaLink()).hasValue(false);
            assertThat(item.getComments()).hasValue("https://example.com/item#comments");
            assertThat(item.getCategories()).containsExactly("Java", "Programming");
            assertThat(item.getEnclosures()).hasSize(1);
            assertThat(item.getEnclosures().get(0).getUrl()).isEqualTo("https://example.com/audio.mp3");
            assertThat(item.getEnclosures().get(0).getType()).isEqualTo("audio/mpeg");
            assertThat(item.getEnclosures().get(0).getLength()).hasValue(12345L);
        }

        @Test
        @DisplayName("空 channel 无 item 应返回空列表")
        void shouldReturnEmptyForEmptyChannel() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Empty Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>No items here</description>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            long count = reader.read("https://example.com/feed").count();
            assertThat(count).isEqualTo(0);
        }

        @Test
        @DisplayName("设置超时时间不应抛出异常")
        void shouldSetTimeoutsWithoutException() {
            RssReader reader = new RssReader();
            reader.setConnectionTimeout(java.time.Duration.ofSeconds(30));
            reader.setRequestTimeout(java.time.Duration.ofSeconds(45));
            reader.setReadTimeout(java.time.Duration.ofSeconds(60));

            assertThat(reader).isNotNull();
        }

        @Test
        @DisplayName("设置零请求超时不应在请求中设置超时")
        void shouldNotSetTimeoutWhenZero() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Test</title>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            HttpResponse<InputStream> response = mockResponse(xml);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(response));

            RssReader reader = new RssReader(httpClient);
            reader.setRequestTimeout(java.time.Duration.ofSeconds(0));

            long count = reader.read("https://example.com/feed").count();
            assertThat(count).isEqualTo(1);
        }

        @Test
        @DisplayName("设置 DateTimeParser 应在解析时使用")
        void shouldUseCustomDateTimeParser() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Test Feed</title>\n" +
                    "        <item>\n" +
                    "            <title>Test Item</title>\n" +
                    "            <pubDate>Mon, 15 Jul 2024 12:00:00 +0000</pubDate>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            DateTimeParser customParser = new DateTimeParser() {
                @Override
                public java.time.ZonedDateTime parse(String timestamp) {
                    return java.time.ZonedDateTime.parse("2024-01-01T00:00:00Z");
                }

                @Override
                public java.time.Instant toInstant(String dateTime) {
                    return java.time.Instant.parse("2024-01-01T00:00:00Z");
                }
            };
            reader.setDateTimeParser(customParser);

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getPubDate()).hasValue("Mon, 15 Jul 2024 12:00:00 +0000");
        }

        @Test
        @DisplayName("解析 content:encoded 标签应映射到 content 字段")
        void shouldParseContentEncoded() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\" xmlns:content=\"http://purl.org/rss/1.0/modules/content/\">\n" +
                    "    <channel>\n" +
                    "        <title>Content Feed</title>\n" +
                    "        <item>\n" +
                    "            <title>Item with content</title>\n" +
                    "            <description>Short description</description>\n" +
                    "            <content:encoded><![CDATA[<p>Full article content here</p>]]></content:encoded>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getContent()).hasValue("<p>Full article content here</p>");
            assertThat(items.get(0).getDescription()).hasValue("Short description");
        }

        @Test
        @DisplayName("解析 Dublin Core 扩展标签")
        void shouldParseDublinCoreExtensions() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                    "    <channel>\n" +
                    "        <dc:title>DC Title</dc:title>\n" +
                    "        <dc:creator>DC Creator</dc:creator>\n" +
                    "        <dc:date>2024-07-15T12:00:00Z</dc:date>\n" +
                    "        <dc:rights>Copyright DC</dc:rights>\n" +
                    "        <dc:language>en</dc:language>\n" +
                    "        <dc:subject>DC Subject</dc:subject>\n" +
                    "        <item>\n" +
                    "            <dc:title>DC Item Title</dc:title>\n" +
                    "            <dc:creator>DC Item Creator</dc:creator>\n" +
                    "            <dc:date>2024-07-15T12:00:00Z</dc:date>\n" +
                    "            <dc:identifier>dc-id-123</dc:identifier>\n" +
                    "            <dc:description>DC Item Description</dc:description>\n" +
                    "            <dc:content>DC Item Content</dc:content>\n" +
                    "            <dc:subject>Java</dc:subject>\n" +
                    "            <dc:subject>Programming</dc:subject>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getTitle()).isEqualTo("DC Title");
            assertThat(channel.getManagingEditor()).hasValue("DC Creator");
            assertThat(channel.getCopyright()).hasValue("Copyright DC");
            assertThat(channel.getLanguage()).hasValue("en");

            Item item = items.get(0);
            assertThat(item.getTitle()).hasValue("DC Item Title");
            assertThat(item.getAuthor()).hasValue("DC Item Creator");
            assertThat(item.getGuid()).hasValue("dc-id-123");
            assertThat(item.getDescription()).hasValue("DC Item Description");
            assertThat(item.getContent()).hasValue("DC Item Content");
            assertThat(item.getCategories()).contains("Java", "Programming");
        }

        @Test
        @DisplayName("解析 Atom Entry 包含 content 和 updated 字段")
        void shouldParseAtomEntryContentAndUpdated() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                    "<feed xmlns=\"http://www.w3.org/2005/Atom\">\n" +
                    "  <title>Atom Content Feed</title>\n" +
                    "  <link href=\"https://atom.example.com/\"/>\n" +
                    "  <updated>2024-07-15T12:00:00Z</updated>\n" +
                    "  <entry>\n" +
                    "    <title>Atom Entry with Content</title>\n" +
                    "    <link href=\"https://atom.example.com/entry1\"/>\n" +
                    "    <id>atom-entry-1</id>\n" +
                    "    <updated>2024-07-16T10:00:00Z</updated>\n" +
                    "    <summary>Summary of the entry</summary>\n" +
                    "    <content type=\"html\"><![CDATA[<p>Full content of the Atom entry</p>]]></content>\n" +
                    "    <author>\n" +
                    "      <name>Atom Author</name>\n" +
                    "    </author>\n" +
                    "    <category term=\"Atom\"/>\n" +
                    "    <category term=\"Feed\"/>\n" +
                    "  </entry>\n" +
                    "</feed>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Item item = items.get(0);
            assertThat(item.getTitle()).hasValue("Atom Entry with Content");
            assertThat(item.getDescription()).hasValue("Summary of the entry");
            assertThat(item.getContent()).hasValue("<p>Full content of the Atom entry</p>");
            assertThat(item.getUpdated()).hasValue("2024-07-16T10:00:00Z");
            assertThat(item.getAuthor()).hasValue("Atom Author");
            assertThat(item.getCategories()).containsExactly("Atom", "Feed");
        }
    }

    @Nested
    @DisplayName("FeedFilter 与高级解析")
    class FeedFilterAndAdvancedParsingTest {

        @Test
        @DisplayName("FeedFilter 应在解析前过滤数据流")
        void shouldApplyFeedFilterBeforeParsing() throws IOException {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Original Title</title>\n" +
                    "        <item>\n" +
                    "            <title>Original Item</title>\n" +
                    "            <description>Original description</description>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            InputStream is = new ByteArrayInputStream(xml.getBytes());

            FeedFilter filter = feedStream -> {
                try {
                    String content = new String(feedStream.readAllBytes());
                    content = content.replace("Original Title", "Filtered Title");
                    content = content.replace("Original Item", "Filtered Item");
                    return new ByteArrayInputStream(content.getBytes());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            };

            RssReader reader = new RssReader();
            reader.addFeedFilter(filter);

            List<Item> items = reader.read(is).collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getChannel().getTitle()).isEqualTo("Filtered Title");
            assertThat(items.get(0).getTitle()).hasValue("Filtered Item");
        }

        @Test
        @DisplayName("多个 FeedFilter 应按顺序应用")
        void shouldApplyMultipleFeedFiltersInOrder() throws IOException {
            String xml = "<?xml version=\"1.0\"?>\n" +
                    "<rss><channel><title>Step0</title><item><title>Item0</title></item></channel></rss>";

            InputStream is = new ByteArrayInputStream(xml.getBytes());

            FeedFilter filter1 = feedStream -> {
                try {
                    String content = new String(feedStream.readAllBytes());
                    content = content.replace("Step0", "Step1");
                    content = content.replace("Item0", "Item1");
                    return new ByteArrayInputStream(content.getBytes());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            };

            FeedFilter filter2 = feedStream -> {
                try {
                    String content = new String(feedStream.readAllBytes());
                    content = content.replace("Step1", "Step2");
                    content = content.replace("Item1", "Item2");
                    return new ByteArrayInputStream(content.getBytes());
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            };

            RssReader reader = new RssReader();
            reader.addFeedFilter(filter1);
            reader.addFeedFilter(filter2);

            List<Item> items = reader.read(is).collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getChannel().getTitle()).isEqualTo("Step2");
            assertThat(items.get(0).getTitle()).hasValue("Item2");
        }

        @Test
        @DisplayName("集合 URL 中一个失败应返回其他成功的 items")
        void shouldReturnItemsFromSuccessfulUrlsWhenOneFails() throws Exception {
            String xml1 = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Good Feed</title>\n" +
                    "        <item><title>Good Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            HttpResponse<InputStream> goodResponse = mockResponse(xml1);
            HttpResponse<InputStream> badResponse = Mockito.mock(HttpResponse.class);
            when(badResponse.uri()).thenReturn(URI.create("https://bad.example.com/feed"));
            when(badResponse.statusCode()).thenReturn(500);
            when(badResponse.body()).thenReturn(new ByteArrayInputStream(new byte[0]));
            HttpHeaders badHeaders = HttpHeaders.of(new HashMap<>(), (a, b) -> true);
            when(badResponse.headers()).thenReturn(badHeaders);

            HttpClient httpClient = Mockito.mock(HttpClient.class);
            when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(CompletableFuture.completedFuture(goodResponse))
                    .thenReturn(CompletableFuture.completedFuture(badResponse));

            RssReader reader = new RssReader(httpClient);
            List<Item> items = reader.read(List.of(
                    "https://good.example.com/feed",
                    "https://bad.example.com/feed"
            )).collect(Collectors.toList());

            assertThat(items).hasSize(1);
            assertThat(items.get(0).getTitle()).hasValue("Good Item");
        }

        @Test
        @DisplayName("解析 docs 和 rating 频道字段")
        void shouldParseDocsAndRating() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Docs Rating Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <docs>https://example.com/rss-spec</docs>\n" +
                    "        <rating>PICS rating</rating>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getDocs()).isEqualTo("https://example.com/rss-spec");
            assertThat(channel.getRating()).isEqualTo("PICS rating");
        }

        @Test
        @DisplayName("Atom feed 应解析 rights 和 logo 元素")
        void shouldParseAtomRightsAndLogo() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                    "<feed xmlns=\"http://www.w3.org/2005/Atom\">\n" +
                    "  <title>Atom Logo Feed</title>\n" +
                    "  <link href=\"https://atom.example.com/\"/>\n" +
                    "  <rights>Copyright Atom Rights</rights>\n" +
                    "  <logo>https://atom.example.com/logo.png</logo>\n" +
                    "  <entry>\n" +
                    "    <title>Atom Entry</title>\n" +
                    "    <id>entry-1</id>\n" +
                    "  </entry>\n" +
                    "</feed>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getCopyright()).hasValue("Copyright Atom Rights");
            assertThat(channel.getImage()).isPresent();
            assertThat(channel.getImage().get().getUrl())
                    .isEqualTo("https://atom.example.com/logo.png");
        }
    }

    @Nested
    @DisplayName("扩展 API 与高级配置")
    class ExtensionApiAndAdvancedConfigTest {

        @Test
        @DisplayName("addItemExtension 带属性参数应注册属性映射")
        void shouldAddItemExtensionWithAttribute() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Custom Feed</title>\n" +
                    "        <item>\n" +
                    "            <title>Custom Item</title>\n" +
                    "            <customTag customAttr=\"customValue\">some text</customTag>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            reader.addItemExtension("customTag", "customAttr", (item, value) -> {
            });

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
        }

        @Test
        @DisplayName("addChannelExtension 带属性参数应注册属性映射")
        void shouldAddChannelExtensionWithAttribute() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel customChannelAttr=\"channelValue\">\n" +
                    "        <title>Custom Channel Feed</title>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            reader.addChannelExtension("channel", "customChannelAttr", (channel, value) -> {
            });

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
        }

        @Test
        @DisplayName("addItemExtension 带标签参数应注册标签映射")
        void shouldAddItemExtensionWithTag() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Custom Feed</title>\n" +
                    "        <item>\n" +
                    "            <title>Custom Item</title>\n" +
                    "            <customField>custom value</customField>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            reader.addItemExtension("customField", (item, value) -> {
            });

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
        }

        @Test
        @DisplayName("addChannelExtension 带标签参数应注册标签映射")
        void shouldAddChannelExtensionWithTag() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Custom Feed</title>\n" +
                    "        <customChannelTag>custom channel value</customChannelTag>\n" +
                    "        <item><title>Item</title></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            reader.addChannelExtension("customChannelTag", (channel, value) -> {
            });

            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
        }

        @Test
        @DisplayName("null 标签应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullTagInExtension() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.addItemExtension((String) null, (item, value) -> {}));
            assertThrows(NullPointerException.class, () -> reader.addChannelExtension((String) null, (channel, value) -> {}));
        }

        @Test
        @DisplayName("null consumer 应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullConsumerInExtension() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.addItemExtension("tag", (BiConsumer<Item, String>) null));
            assertThrows(NullPointerException.class, () -> reader.addChannelExtension("tag", (BiConsumer<Channel, String>) null));
        }

        @Test
        @DisplayName("null 属性应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullAttributeInExtension() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.addItemExtension("tag", (String) null, (item, value) -> {}));
            assertThrows(NullPointerException.class, () -> reader.addChannelExtension("tag", (String) null, (channel, value) -> {}));
        }

        @Test
        @DisplayName("addHeader null 值应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullHeader() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.addHeader(null, "value"));
            assertThrows(NullPointerException.class, () -> reader.addHeader("name", null));
        }

        @Test
        @DisplayName("setUserAgent null 应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullUserAgent() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.setUserAgent(null));
        }

        @Test
        @DisplayName("setDateTimeParser null 应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullDateTimeParser() {
            RssReader reader = new RssReader();

            assertThrows(NullPointerException.class, () -> reader.setDateTimeParser(null));
        }

        @Test
        @DisplayName("setConnectionTimeout 正值应正常设置")
        void shouldSetConnectionTimeoutWithPositiveValue() {
            RssReader reader = new RssReader();
            AbstractRssReader<Channel, Item> result = reader.setConnectionTimeout(Duration.ofSeconds(5));
            assertThat(result).isNotNull();
        }

        @Test
        @DisplayName("setRequestTimeout 正值应正常设置")
        void shouldSetRequestTimeoutWithPositiveValue() {
            RssReader reader = new RssReader();
            AbstractRssReader<Channel, Item> result = reader.setRequestTimeout(Duration.ofSeconds(10));
            assertThat(result).isNotNull();
        }

        @Test
        @DisplayName("setReadTimeout 正值应正常设置")
        void shouldSetReadTimeoutWithPositiveValue() {
            RssReader reader = new RssReader();
            AbstractRssReader<Channel, Item> result = reader.setReadTimeout(Duration.ofSeconds(30));
            assertThat(result).isNotNull();
        }
    }

    @Nested
    @DisplayName("RDF 与其他格式解析")
    class RdfAndOtherFormatsTest {

        @Test
        @DisplayName("解析 RDF (RSS 1.0) 格式 feed")
        void shouldParseRdfFeed() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rdf:RDF\n" +
                    "  xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"\n" +
                    "  xmlns=\"http://purl.org/rss/1.0/\"\n" +
                    "  xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                    "  <channel rdf:about=\"https://rdf.example.com/\">\n" +
                    "    <title>RDF Example Feed</title>\n" +
                    "    <link>https://rdf.example.com/</link>\n" +
                    "    <description>RDF 1.0 feed description</description>\n" +
                    "    <dc:language>en-US</dc:language>\n" +
                    "    <items>\n" +
                    "      <rdf:Seq>\n" +
                    "        <rdf:li rdf:resource=\"https://rdf.example.com/item1\"/>\n" +
                    "      </rdf:Seq>\n" +
                    "    </items>\n" +
                    "  </channel>\n" +
                    "  <item rdf:about=\"https://rdf.example.com/item1\">\n" +
                    "    <title>RDF Item Title</title>\n" +
                    "    <link>https://rdf.example.com/item1</link>\n" +
                    "    <description>RDF item description</description>\n" +
                    "    <dc:creator>RDF Author</dc:creator>\n" +
                    "    <dc:date>2023-06-15T10:30:00Z</dc:date>\n" +
                    "  </item>\n" +
                    "</rdf:RDF>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Channel channel = items.get(0).getChannel();
            assertThat(channel.getTitle()).isEqualTo("RDF Example Feed");
            assertThat(channel.getLink()).isEqualTo("https://rdf.example.com/");
            assertThat(channel.getDescription()).isEqualTo("RDF 1.0 feed description");
            assertThat(items.get(0).getTitle()).hasValue("RDF Item Title");
            assertThat(items.get(0).getLink()).hasValue("https://rdf.example.com/item1");
        }

        @Test
        @DisplayName("解析 item 的 source 元素")
        void shouldParseItemSource() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Source Feed</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <item>\n" +
                    "            <title>Item with Source</title>\n" +
                    "            <source url=\"https://other.example.com/rss\">Other Feed</source>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Item item = items.get(0);
            assertThat(item.getTitle()).hasValue("Item with Source");
        }

        @Test
        @DisplayName("解析带有命名空间前缀的标签")
        void shouldParseNamespacedTags() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                    "    <channel>\n" +
                    "        <title>DC Feed</title>\n" +
                    "        <dc:creator>DC Author</dc:creator>\n" +
                    "        <dc:date>2024-01-15T12:00:00Z</dc:date>\n" +
                    "        <item>\n" +
                    "            <title>DC Item</title>\n" +
                    "            <dc:subject>Technology</dc:subject>\n" +
                    "            <dc:subject>Java</dc:subject>\n" +
                    "            <dc:creator>Item Author</dc:creator>\n" +
                    "        </item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(1);
            Item item = items.get(0);
            assertThat(item.getCategories()).contains("Technology", "Java");
            Channel channel = item.getChannel();
            assertThat(channel.getManagingEditor()).hasValue("DC Author");
        }

        @Test
        @DisplayName("空 channel 应返回空流")
        void shouldReturnEmptyForEmptyChannel() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Empty Channel</title>\n" +
                    "        <link>https://example.com/</link>\n" +
                    "        <description>No items here</description>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).isEmpty();
        }

        @Test
        @DisplayName("多个 item 应按顺序解析")
        void shouldParseMultipleItemsInOrder() throws Exception {
            String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<rss version=\"2.0\">\n" +
                    "    <channel>\n" +
                    "        <title>Multi Item Feed</title>\n" +
                    "        <item><title>First Item</title><pubDate>Mon, 01 Jan 2024 00:00:00 GMT</pubDate></item>\n" +
                    "        <item><title>Second Item</title><pubDate>Tue, 02 Jan 2024 00:00:00 GMT</pubDate></item>\n" +
                    "        <item><title>Third Item</title><pubDate>Wed, 03 Jan 2024 00:00:00 GMT</pubDate></item>\n" +
                    "    </channel>\n" +
                    "</rss>";

            RssReader reader = createMockedReader(xml);
            List<Item> items = reader.read("https://example.com/feed")
                    .collect(Collectors.toList());

            assertThat(items).hasSize(3);
            assertThat(items.get(0).getTitle()).hasValue("First Item");
            assertThat(items.get(1).getTitle()).hasValue("Second Item");
            assertThat(items.get(2).getTitle()).hasValue("Third Item");
        }
    }

    @Nested
    @DisplayName("空值与异常验证")
    class NullAndValidationTest {

        @Test
        @DisplayName("null URL 应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullUrl() {
            RssReader reader = new RssReader();
            org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class, () -> {
                reader.read((String) null);
            });
        }

        @Test
        @DisplayName("null URL 集合应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullUrls() {
            RssReader reader = new RssReader();
            org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class, () -> {
                reader.read((java.util.Collection) null);
            });
        }

        @Test
        @DisplayName("null InputStream 应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullInputStream() {
            RssReader reader = new RssReader();
            org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class, () -> {
                reader.read((InputStream) null);
            });
        }

        @Test
        @DisplayName("负的连接超时应抛出 IllegalArgumentException")
        void shouldThrowIllegalArgumentExceptionForNegativeTimeout() {
            RssReader reader = new RssReader();
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> {
                reader.setConnectionTimeout(java.time.Duration.ofSeconds(-1));
            });
        }

        @Test
        @DisplayName("null 连接超时应抛出 NullPointerException")
        void shouldThrowNullPointerExceptionForNullConnectionTimeout() {
            RssReader reader = new RssReader();
            org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class, () -> {
                reader.setConnectionTimeout(null);
            });
        }
    }
}
