import test from "node:test";
import assert from "node:assert/strict";
import { OUTCOME_META, outcomeMeta } from "./outcome.js";

test("outcomeMeta maps each supported outcome", () => {
  assert.equal(outcomeMeta("DIAGNOSED_ONLY"), OUTCOME_META.DIAGNOSED_ONLY);
  assert.equal(outcomeMeta("AUTO_RESOLVED"), OUTCOME_META.AUTO_RESOLVED);
  assert.equal(outcomeMeta("ESCALATED_TO_HUMAN"), OUTCOME_META.ESCALATED_TO_HUMAN);
});

test("outcomeMeta safely falls back for unknown and missing outcomes", () => {
  assert.equal(outcomeMeta("UNEXPECTED"), OUTCOME_META.DIAGNOSED_ONLY);
  assert.equal(outcomeMeta(undefined), OUTCOME_META.DIAGNOSED_ONLY);
});
