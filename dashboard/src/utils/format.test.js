import test from "node:test";
import assert from "node:assert/strict";
import { relativeTime, shortTraceId } from "./format.js";

test("relativeTime formats recent, minute, and hour intervals", () => {
  const originalNow = Date.now;
  try {
    Date.now = () => 10_000_000;
    assert.equal(relativeTime(10_000 - 2), "just now");
    assert.equal(relativeTime(10_000 - 65), "1m ago");
    assert.equal(relativeTime(10_000 - 3_700), "1h ago");
  } finally {
    Date.now = originalNow;
  }
});

test("shortTraceId handles regular and missing IDs", () => {
  assert.equal(shortTraceId("12345678-aaaa-bbbb-cccc"), "12345678");
  assert.equal(shortTraceId(null), "?");
  assert.equal(shortTraceId(""), "?");
});
