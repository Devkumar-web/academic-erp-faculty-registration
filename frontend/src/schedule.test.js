import test from "node:test";
import assert from "node:assert/strict";
import { conflicts } from "./schedule.js";
const meeting = (day, startTime, endTime) => ({ day, startTime, endTime });
const selected = {
  meetings: [meeting(1, "09:00", "10:00"), meeting(3, "09:00", "10:00")],
};
test("finds partial overlap on a second meeting and an identical slot", () => {
  for (const m of [meeting(3, "09:30", "10:30"), meeting(1, "09:00", "10:00")])
    assert.equal(conflicts({ meetings: [m] }, [selected]), selected);
});
test("adjacent slots and different weekdays remain selectable", () => {
  for (const m of [meeting(1, "10:00", "11:00"), meeting(2, "09:00", "10:00")])
    assert.equal(conflicts({ meetings: [m] }, [selected]), undefined);
});
