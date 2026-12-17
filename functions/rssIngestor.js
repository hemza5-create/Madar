const crypto = require("node:crypto");

const COLLECTION_RSS_ARTICLES = "rss_articles";
const TRACKING_QUERY_PARAMS = new Set([
  "utm_source",
  "utm_medium",
  "utm_campaign",
  "utm_term",
  "utm_content",
  "fbclid",
  "gclid",
  "mc_cid",
  "mc_eid",
  "ocid"
]);

/**
 * Normalizes an article URL by removing tracking parameters and trailing slashes
 * so duplicate articles with tracking variations map to the same canonical key.
 */
function normalizeArticleLink(rawLink) {
  if (!rawLink || typeof rawLink !== "string") return "";
  const trimmed = rawLink.trim();
  if (!trimmed) return "";

  try {
    const parsed = new URL(trimmed);
    for (const key of [...parsed.searchParams.keys()]) {
      if (TRACKING_QUERY_PARAMS.has(key.toLowerCase())) {
        parsed.searchParams.delete(key);
      }
    }
    parsed.hash = "";
    let formatted = parsed.toString();
    if (formatted.endsWith("/") && parsed.pathname !== "/") {
      formatted = formatted.slice(0, -1);
    }
    return formatted;
  } catch {
    return trimmed;
  }
}

/**
 * Strips HTML tags and normalizes whitespace from RSS text/descriptions.
 */
function stripHtml(raw) {
  if (!raw || typeof raw !== "string") return "";
  return raw
    .replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, "\"")
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/\s+/g, " ")
    .trim();
}

/**
 * Extracts a clean summary from rss-parser item fields.
 */
function extractSummary(item, maxLength = 500) {
  const candidate =
    item.contentSnippet ||
    item.summary ||
    item.description ||
    item.content ||
    item["content:encoded"] ||
    "";
  const cleaned = stripHtml(candidate);
  if (cleaned.length <= maxLength) return cleaned;
  return `${cleaned.slice(0, maxLength - 1).trimEnd()}…`;
}

/**
 * Normalizes RSS/Atom/RDF publication dates into a valid Date object.
 */
function normalizePubDate(item) {
  const rawDate = item.isoDate || item.pubDate || item["dc:date"] || "";
  if (rawDate) {
    const parsed = new Date(rawDate);
    if (!Number.isNaN(parsed.getTime())) {
      return parsed;
    }
  }
  return new Date();
}

/**
 * Generates a deterministic Firestore-safe document ID (^[a-zA-Z0-9_-]+$).
 */
function buildArticleDocId(canonicalLink, fallbackKey) {
  const basis = canonicalLink || fallbackKey;
  return crypto.createHash("sha256").update(basis).digest("hex").slice(0, 48);
}

/**
 * Maps a raw rss-parser item + feed descriptor into a clean Firestore document payload.
 */
function mapRssItemToArticle(item, feed) {
  const title = stripHtml(item.title || "");
  if (!title) return null;

  const rawLink = (item.link || item.guid || "").trim();
  const canonicalLink = normalizeArticleLink(rawLink);
  const link = canonicalLink || feed.url;
  const pubDateObj = normalizePubDate(item);
  const summary = extractSummary(item) || `${feed.name} — ${title}`;
  const docId = buildArticleDocId(canonicalLink, `${feed.id}::${title}`);

  return {
    docId,
    data: {
      title,
      link,
      canonicalLink: canonicalLink || link,
      publishedAtIso: pubDateObj.toISOString(),
      publishedAtMs: pubDateObj.getTime(),
      summary,
      sourceId: feed.id,
      sourceName: feed.name,
      country: feed.country,
      region: feed.region
    }
  };
}

/**
 * Fetches an RSS feed using rss-parser, trying fallback URLs if the primary fails.
 */
async function fetchFeedWithFallback(parser, feed, logger) {
  const urlsToTry = [feed.url, ...(feed.fallbackUrls || [])];
  let lastError = null;

  for (const candidateUrl of urlsToTry) {
    try {
      const parsed = await parser.parseURL(candidateUrl);
      if (parsed && Array.isArray(parsed.items) && parsed.items.length > 0) {
        return { parsed, activeUrl: candidateUrl };
      }
    } catch (err) {
      lastError = err;
      logger?.warn?.(`[RSS] Failed ${feed.id} at ${candidateUrl}: ${err.message}`);
    }
  }

  throw lastError || new Error(`All RSS URLs failed for ${feed.id}`);
}

/**
 * Iterates over an array of RSS feed sources, extracts title/link/publishedAt/summary,
 * and stores only non-duplicate articles in Firestore.
 */
async function syncRssFeedsToFirestore({
  db,
  parser,
  feeds,
  FieldValue,
  Timestamp,
  collectionName = COLLECTION_RSS_ARTICLES,
  maxItemsPerFeed = 15,
  logger = console
}) {
  const stats = {
    feedsTotal: feeds.length,
    feedsSucceeded: 0,
    feedsFailed: 0,
    articlesParsed: 0,
    articlesInserted: 0,
    duplicatesSkipped: 0,
    errors: []
  };

  const candidatesById = new Map();

  for (const feed of feeds) {
    try {
      const { parsed, activeUrl } = await fetchFeedWithFallback(parser, feed, logger);
      stats.feedsSucceeded += 1;

      const items = (parsed.items || []).slice(0, maxItemsPerFeed);
      for (const rawItem of items) {
        const mapped = mapRssItemToArticle(rawItem, feed);
        if (!mapped) continue;

        stats.articlesParsed += 1;
        if (candidatesById.has(mapped.docId)) {
          stats.duplicatesSkipped += 1;
          continue;
        }
        candidatesById.set(mapped.docId, { ...mapped, feedUrl: activeUrl });
      }
    } catch (err) {
      stats.feedsFailed += 1;
      stats.errors.push({ feedId: feed.id, message: err.message });
      logger?.error?.(`[RSS] Source ${feed.id} unavailable: ${err.message}`);
    }
  }

  if (candidatesById.size === 0) {
    return stats;
  }

  const collectionRef = db.collection(collectionName);
  const allCandidates = Array.from(candidatesById.values());
  const BATCH_CHUNK_SIZE = 100;

  for (let i = 0; i < allCandidates.length; i += BATCH_CHUNK_SIZE) {
    const chunk = allCandidates.slice(i, i + BATCH_CHUNK_SIZE);
    const refs = chunk.map((entry) => collectionRef.doc(entry.docId));

    // Step 1: Check existing documents in Firestore to filter out duplicates cleanly
    const existingSnapshots = await db.getAll(...refs);

    for (let j = 0; j < chunk.length; j += 1) {
      const entry = chunk[j];
      const existingSnap = existingSnapshots[j];

      if (existingSnap && existingSnap.exists) {
        stats.duplicatesSkipped += 1;
        continue;
      }

      const payload = {
        ...entry.data,
        feedUrl: entry.feedUrl,
        publishedAt: Timestamp
          ? Timestamp.fromMillis(entry.data.publishedAtMs)
          : new Date(entry.data.publishedAtMs),
        createdAt: FieldValue ? FieldValue.serverTimestamp() : new Date()
      };

      // Step 2: Atomic create() guarantees zero duplicates even under concurrent runs
      try {
        await refs[j].create(payload);
        stats.articlesInserted += 1;
      } catch (err) {
        // gRPC code 6 = ALREADY_EXISTS
        if (err && (err.code === 6 || /ALREADY_EXISTS/i.test(String(err.message)))) {
          stats.duplicatesSkipped += 1;
        } else {
          throw err;
        }
      }
    }
  }

  return stats;
}

/**
 * Queries pre-processed and deduplicated articles from Firestore ordered newest-first
 * so mobile clients receive compact JSON without running XML parsing on-device.
 */
async function readProcessedArticlesFromFirestore({
  db,
  collectionName = COLLECTION_RSS_ARTICLES,
  region = null,
  sourceId = null,
  limit = 40
}) {
  let query = db.collection(collectionName);
  if (region) {
    query = query.where("region", "==", region);
  }
  if (sourceId) {
    query = query.where("sourceId", "==", sourceId);
  }
  const safeLimit = Math.min(Math.max(Number(limit) || 40, 1), 100);
  const snapshot = await query
    .orderBy("publishedAtMs", "desc")
    .limit(safeLimit)
    .get();

  return snapshot.docs.map((doc) => {
    const data = doc.data() || {};
    return {
      id: doc.id,
      title: data.title || "",
      link: data.link || "",
      summary: data.summary || "",
      publishedAtIso: data.publishedAtIso || "",
      publishedAtMs: Number(data.publishedAtMs) || 0,
      sourceId: data.sourceId || "",
      sourceName: data.sourceName || "",
      country: data.country || "",
      region: data.region || "global"
    };
  });
}

module.exports = {
  COLLECTION_RSS_ARTICLES,
  normalizeArticleLink,
  stripHtml,
  extractSummary,
  normalizePubDate,
  buildArticleDocId,
  mapRssItemToArticle,
  syncRssFeedsToFirestore,
  readProcessedArticlesFromFirestore
};
