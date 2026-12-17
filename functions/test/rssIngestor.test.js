const { test } = require("node:test");
const assert = require("node:assert/strict");

const { RSS_FEEDS } = require("../rssSources");
const {
  normalizeArticleLink,
  stripHtml,
  buildArticleDocId,
  mapRssItemToArticle,
  syncRssFeedsToFirestore,
  readProcessedArticlesFromFirestore
} = require("../rssIngestor");

function createInMemoryFirestoreMock() {
  const store = new Map();

  function makeDocRef(collectionName, docId) {
    const key = `${collectionName}/${docId}`;
    return {
      id: docId,
      path: key,
      async get() {
        return {
          exists: store.has(key),
          data: () => store.get(key)
        };
      },
      async create(payload) {
        if (store.has(key)) {
          const err = new Error(`ALREADY_EXISTS: ${key}`);
          err.code = 6;
          throw err;
        }
        store.set(key, payload);
      }
    };
  }

  function buildQuery(name, filters = [], orderField = null, orderDir = "asc", maxCount = Infinity) {
    return {
      where(field, op, value) {
        return buildQuery(name, [...filters, { field, op, value }], orderField, orderDir, maxCount);
      },
      orderBy(field, dir = "asc") {
        return buildQuery(name, filters, field, dir, maxCount);
      },
      limit(count) {
        return buildQuery(name, filters, orderField, orderDir, count);
      },
      async get() {
        const prefix = `${name}/`;
        let entries = [];
        for (const [key, value] of store.entries()) {
          if (key.startsWith(prefix)) {
            entries.push({ id: key.slice(prefix.length), data: value });
          }
        }
        for (const filter of filters) {
          if (filter.op === "==") {
            entries = entries.filter((item) => item.data[filter.field] === filter.value);
          }
        }
        if (orderField) {
          entries.sort((a, b) => {
            const left = Number(a.data[orderField]) || 0;
            const right = Number(b.data[orderField]) || 0;
            return orderDir === "desc" ? right - left : left - right;
          });
        }
        const sliced = entries.slice(0, maxCount);
        return {
          docs: sliced.map((entry) => ({
            id: entry.id,
            data: () => entry.data
          }))
        };
      }
    };
  }

  return {
    store,
    collection(name) {
      return {
        doc(id) {
          return makeDocRef(name, id);
        },
        ...buildQuery(name)
      };
    },
    async getAll(...refs) {
      return refs.map((ref) => ({
        exists: store.has(ref.path),
        data: () => store.get(ref.path)
      }));
    }
  };
}

test("RSS_FEEDS array includes all 11 global and regional sources", () => {
  assert.equal(RSS_FEEDS.length, 11);
  const urls = RSS_FEEDS.map((f) => f.url);
  assert.ok(urls.includes("https://feeds.bbci.co.uk/news/rss.xml"));
  assert.ok(urls.includes("https://feeds.reuters.com/reuters/topNews"));
  assert.ok(urls.includes("https://rss.cnn.com/rss/edition.rss"));
  assert.ok(urls.includes("https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml"));
  assert.ok(urls.includes("https://www.theguardian.com/world/rss"));
  assert.ok(urls.includes("https://www.aljazeera.net/opensite/rss/all-articles"));
  assert.ok(urls.includes("https://www.alarabiya.net/rss/recent-articles"));
  assert.ok(urls.includes("https://www.france24.com/en/rss"));
  assert.ok(urls.includes("https://rss.dw.com/rdf/rss-en-inter"));
  assert.ok(urls.includes("https://www.rt.com/rss/news/"));
  assert.ok(urls.includes("https://www3.nhk.or.jp/nhkworld/rss/news/rss.xml"));
});

test("normalizeArticleLink strips tracking params so duplicate URLs share one ID", () => {
  const rawA = "https://www.bbc.com/news/world-123/?utm_source=rss&utm_medium=feed";
  const rawB = "https://www.bbc.com/news/world-123#comments";
  const canonA = normalizeArticleLink(rawA);
  const canonB = normalizeArticleLink(rawB);
  assert.equal(canonA, "https://www.bbc.com/news/world-123");
  assert.equal(canonA, canonB);
  assert.equal(buildArticleDocId(canonA), buildArticleDocId(canonB));
});

test("mapRssItemToArticle cleans HTML and extracts title, link, publishedAtIso, and summary", () => {
  const mapped = mapRssItemToArticle(
    {
      title: "<b>Global</b> Climate &amp; Tech Accord",
      link: "https://www.theguardian.com/world/2026/12/17/accord?utm_source=rss",
      isoDate: "2026-12-17T08:00:00Z",
      content: "<p>Full report on <strong>renewable energy</strong> initiatives.</p>"
    },
    RSS_FEEDS[4]
  );

  assert.ok(mapped);
  assert.equal(mapped.data.title, "Global Climate & Tech Accord");
  assert.equal(mapped.data.link, "https://www.theguardian.com/world/2026/12/17/accord");
  assert.equal(mapped.data.publishedAtIso, "2026-12-17T08:00:00.000Z");
  assert.equal(mapped.data.summary, "Full report on renewable energy initiatives.");
  assert.equal(stripHtml("<p>أخبار &quot;مدار&quot;</p>"), "أخبار \"مدار\"");
});

test("syncRssFeedsToFirestore inserts new articles and deduplicates repeated runs", async () => {
  const db = createInMemoryFirestoreMock();
  const mockFeeds = RSS_FEEDS.slice(0, 2);

  const parser = {
    async parseURL(url) {
      if (url.includes("bbci.co.uk")) {
        return {
          items: [
            {
              title: "BBC Headline One",
              link: "https://www.bbc.com/news/story-1?utm_source=feed",
              pubDate: "Thu, 17 Dec 2026 09:00:00 GMT",
              contentSnippet: "Summary of BBC headline one."
            },
            {
              // Duplicate in same feed with different tracking param
              title: "BBC Headline One",
              link: "https://www.bbc.com/news/story-1",
              pubDate: "Thu, 17 Dec 2026 09:00:00 GMT",
              contentSnippet: "Summary of BBC headline one."
            }
          ]
        };
      }
      return {
        items: [
          {
            title: "Reuters Global Brief",
            link: "https://www.reuters.com/world/brief-1",
            isoDate: "2026-12-17T09:15:00Z",
            contentSnippet: "Markets and energy update."
          }
        ]
      };
    }
  };

  const silentLogger = { info() {}, warn() {}, error() {} };

  const firstRun = await syncRssFeedsToFirestore({
    db,
    parser,
    feeds: mockFeeds,
    logger: silentLogger
  });

  assert.equal(firstRun.feedsSucceeded, 2);
  assert.equal(firstRun.articlesInserted, 2);
  assert.equal(firstRun.duplicatesSkipped, 1);
  assert.equal(db.store.size, 2);

  // Second run with exact same feeds must insert 0 and skip 3 duplicates
  const secondRun = await syncRssFeedsToFirestore({
    db,
    parser,
    feeds: mockFeeds,
    logger: silentLogger
  });

  assert.equal(secondRun.articlesInserted, 0);
  assert.equal(secondRun.duplicatesSkipped, 3);
  assert.equal(db.store.size, 2);
});

test("readProcessedArticlesFromFirestore filters by region/source and sorts newest first", async () => {
  const db = createInMemoryFirestoreMock();
  await db.collection("rss_articles").doc("a1").create({
    title: "Older Global",
    link: "https://feeds.bbci.co.uk/1",
    summary: "Summary 1",
    publishedAtIso: "2026-03-01T10:00:00.000Z",
    publishedAtMs: 1772359200000,
    sourceId: "bbc",
    sourceName: "BBC News",
    country: "UK",
    region: "global"
  });
  await db.collection("rss_articles").doc("a2").create({
    title: "Newest Regional",
    link: "https://www.aljazeera.net/2",
    summary: "Summary 2",
    publishedAtIso: "2026-03-01T12:00:00.000Z",
    publishedAtMs: 1772366400000,
    sourceId: "aljazeera",
    sourceName: "Al Jazeera",
    country: "Qatar",
    region: "middle_east_world"
  });
  await db.collection("rss_articles").doc("a3").create({
    title: "Newest Global",
    link: "https://rss.cnn.com/3",
    summary: "Summary 3",
    publishedAtIso: "2026-03-01T14:00:00.000Z",
    publishedAtMs: 1772373600000,
    sourceId: "cnn",
    sourceName: "CNN",
    country: "USA",
    region: "global"
  });

  const allSorted = await readProcessedArticlesFromFirestore({ db, limit: 10 });
  assert.equal(allSorted.length, 3);
  assert.deepEqual(
    allSorted.map((item) => item.id),
    ["a3", "a2", "a1"]
  );

  const globalOnly = await readProcessedArticlesFromFirestore({
    db,
    region: "global",
    limit: 10
  });
  assert.equal(globalOnly.length, 2);
  assert.deepEqual(
    globalOnly.map((item) => item.id),
    ["a3", "a1"]
  );

  const alJazeeraOnly = await readProcessedArticlesFromFirestore({
    db,
    sourceId: "aljazeera",
    limit: 5
  });
  assert.equal(alJazeeraOnly.length, 1);
  assert.equal(alJazeeraOnly[0].title, "Newest Regional");
});

