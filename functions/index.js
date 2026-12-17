const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onRequest } = require("firebase-functions/v2/https");
const logger = require("firebase-functions/logger");
const RSSParser = require("rss-parser");

const { RSS_FEEDS } = require("./rssSources");
const {
  syncRssFeedsToFirestore,
  readProcessedArticlesFromFirestore
} = require("./rssIngestor");

initializeApp();

const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-499337d6-a61d-4712-bb48-630676314abb";

const db = getFirestore(FIRESTORE_DATABASE_ID);

function createRssParser() {
  return new RSSParser({
    timeout: 15000,
    headers: {
      "User-Agent": "MadarGlobalNewsBot/1.0 (+https://madar.global)",
      Accept: "application/rss+xml, application/rdf+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8"
    },
    customFields: {
      item: [
        ["description", "description"],
        ["dc:date", "dc:date"],
        ["content:encoded", "content:encoded"]
      ]
    }
  });
}

/**
 * Scheduled Cloud Function:
 * Runs every 30 minutes, parses all global & Middle East/world RSS links with rss-parser,
 * extracts title, link, publishedAt, and summary, and stores unique articles in Firestore.
 */
exports.fetchGlobalRssFeeds = onSchedule(
  {
    schedule: "every 30 minutes",
    timeZone: "UTC",
    region: "europe-west2",
    memory: "512MiB",
    timeoutSeconds: 120
  },
  async () => {
    const parser = createRssParser();
    const summary = await syncRssFeedsToFirestore({
      db,
      parser,
      feeds: RSS_FEEDS,
      FieldValue,
      Timestamp,
      logger
    });

    logger.info("Scheduled RSS ingestion finished", summary);
    return summary;
  }
);

/**
 * HTTPS API Endpoint:
 * Serves pre-processed, deduplicated news articles from Firestore to Madar Android clients
 * so the app offloads heavy RSS XML parsing to the backend.
 */
exports.getProcessedNewsFeed = onRequest(
  {
    region: "europe-west2",
    memory: "256MiB",
    cors: true
  },
  async (req, res) => {
    try {
      const region = typeof req.query.region === "string" ? req.query.region.trim() : null;
      const sourceId = typeof req.query.sourceId === "string" ? req.query.sourceId.trim() : null;
      const limit = Number(req.query.limit) || 44;

      const articles = await readProcessedArticlesFromFirestore({
        db,
        region: region || null,
        sourceId: sourceId || null,
        limit
      });

      res.set("Cache-Control", "public, max-age=120, s-maxage=300");
      res.status(200).json({
        status: "ok",
        generatedAtMs: Date.now(),
        count: articles.length,
        articles
      });
    } catch (err) {
      logger.error("Failed to serve processed news feed", err);
      res.status(500).json({
        status: "error",
        message: "Failed to load processed news articles"
      });
    }
  }
);
