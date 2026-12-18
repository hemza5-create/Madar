const RSS_FEEDS = [
  {
    id: "bbc",
    name: "BBC News",
    country: "UK",
    region: "global",
    url: "https://feeds.bbci.co.uk/news/rss.xml",
    fallbackUrls: ["https://feeds.bbci.co.uk/news/world/rss.xml"]
  },
  {
    id: "reuters",
    name: "Reuters",
    country: "Global",
    region: "global",
    url: "https://feeds.reuters.com/reuters/topNews",
    fallbackUrls: [
      "https://www.reuters.com/rssFeed/topNews",
      "https://news.google.com/rss/search?q=site:reuters.com&hl=en-US&gl=US&ceid=US:en"
    ]
  },
  {
    id: "cnn",
    name: "CNN",
    country: "USA",
    region: "global",
    url: "https://rss.cnn.com/rss/edition.rss",
    fallbackUrls: [
      "https://rss.cnn.com/rss/edition_world.rss",
      "https://news.google.com/rss/search?q=site:cnn.com&hl=en-US&gl=US&ceid=US:en"
    ]
  },
  {
    id: "nytimes",
    name: "New York Times",
    country: "USA",
    region: "global",
    url: "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml",
    fallbackUrls: ["https://rss.nytimes.com/services/xml/rss/nyt/World.xml"]
  },
  {
    id: "guardian",
    name: "The Guardian",
    country: "UK",
    region: "global",
    url: "https://www.theguardian.com/world/rss",
    fallbackUrls: ["https://www.theguardian.com/international/rss"]
  },
  {
    id: "aljazeera",
    name: "Al Jazeera",
    country: "Qatar",
    region: "middle_east_world",
    url: "https://www.aljazeera.net/opensite/rss/all-articles",
    fallbackUrls: [
      "https://www.aljazeera.net/aljazeerarss/a7c186be-1baa-4bd4-9d80-a84db769f779/73d0e1b4-532f-45ef-b135-bfdff8b8cab9",
      "https://www.aljazeera.net/opensite/rss/allarticles",
      "https://news.google.com/rss/search?q=site:aljazeera.net&hl=ar&gl=QA&ceid=QA:ar"
    ]
  },
  {
    id: "alarabiya",
    name: "Al Arabiya",
    country: "UAE",
    region: "middle_east_world",
    url: "https://www.alarabiya.net/rss/recent-articles",
    fallbackUrls: [
      "https://www.alarabiya.net/tools/mrss",
      "https://english.alarabiya.net/tools/mrss",
      "https://news.google.com/rss/search?q=site:alarabiya.net&hl=ar&gl=AE&ceid=AE:ar"
    ]
  },
  {
    id: "france24",
    name: "France 24",
    country: "France",
    region: "middle_east_world",
    url: "https://www.france24.com/en/rss",
    fallbackUrls: ["https://www.france24.com/ar/rss"]
  },
  {
    id: "dw",
    name: "Deutsche Welle",
    country: "Germany",
    region: "middle_east_world",
    url: "https://rss.dw.com/rdf/rss-en-inter",
    fallbackUrls: [
      "https://rss.dw.com/rdf/rss-ar-all",
      "https://rss.dw.com/xml/rss-en-all"
    ]
  },
  {
    id: "rt",
    name: "RT News",
    country: "Russia",
    region: "middle_east_world",
    url: "https://www.rt.com/rss/news/",
    fallbackUrls: ["https://arabic.rt.com/rss/"]
  },
  {
    id: "nhk",
    name: "NHK World",
    country: "Japan",
    region: "middle_east_world",
    url: "https://www3.nhk.or.jp/nhkworld/rss/news/rss.xml",
    fallbackUrls: [
      "https://www3.nhk.or.jp/nhkworld/en/news/rss.xml",
      "https://news.google.com/rss/search?q=site:nhk.or.jp+nhkworld&hl=en-US&gl=US&ceid=US:en",
      "https://www3.nhk.or.jp/rss/news/cat0.xml"
    ]
  }
];

module.exports = { RSS_FEEDS };
