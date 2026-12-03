import { useEffect, useState } from "react";
import { getMyHours, saveMyHours } from "../api.js";

const DAY_NAMES = {
  MONDAY: "Monday", TUESDAY: "Tuesday", WEDNESDAY: "Wednesday", THURSDAY: "Thursday",
  FRIDAY: "Friday", SATURDAY: "Saturday", SUNDAY: "Sunday",
};
const MAX_BLOCKS = 3;

// "00:00", "00:15", ... "23:45"
const TIMES = Array.from({ length: 96 }, (_, i) =>
  `${String(Math.floor(i / 4)).padStart(2, "0")}:${String((i % 4) * 15).padStart(2, "0")}`);

// "13:30" -> "1:30 PM"
export function timeLabel(t) {
  const [h, m] = t.split(":").map(Number);
  return `${((h + 11) % 12) + 1}:${String(m).padStart(2, "0")} ${h < 12 ? "AM" : "PM"}`;
}

export function zoneLabel(zone) {
  return zone === "America/New_York" ? "Eastern Time" : zone;
}

// A therapist's weekly available hours. Patients can only book open times inside these hours.
export default function HoursEditor() {
  const [days, setDays] = useState(null);
  const [usingDefault, setUsingDefault] = useState(false);
  const [zone, setZone] = useState("");
  const [message, setMessage] = useState({ text: "", kind: "" });
  const [saving, setSaving] = useState(false);
  const [dirty, setDirty] = useState(false);

  useEffect(() => {
    getMyHours()
      .then((h) => {
        setDays(h.days);
        setUsingDefault(h.usingDefault);
        setZone(h.timeZone);
      })
      .catch((err) => setMessage({ text: err.message, kind: "error" }));
  }, []);

  function update(dayIndex, change) {
    setDays((ds) => ds.map((d, i) => (i === dayIndex ? { ...d, ranges: change(d.ranges) } : d)));
    setDirty(true);
    setMessage({ text: "", kind: "" });
  }

  const toggleDay = (i, on) => update(i, () => (on ? [{ start: "09:00", end: "17:00" }] : []));
  const setRange = (i, r, field, value) =>
    update(i, (ranges) => ranges.map((x, j) => (j === r ? { ...x, [field]: value } : x)));
  const addBlock = (i) => update(i, (ranges) => {
    const last = ranges[ranges.length - 1];
    const startIdx = Math.min(TIMES.indexOf(last.end) + 4, 92); // an hour after the last block
    return [...ranges, { start: TIMES[startIdx], end: TIMES[Math.min(startIdx + 4, 95)] }];
  });
  const removeBlock = (i, r) => update(i, (ranges) => ranges.filter((_, j) => j !== r));

  function copyToWeekdays(i) {
    const ranges = days[i].ranges;
    setDays((ds) => ds.map((d) =>
      ["SATURDAY", "SUNDAY"].includes(d.day) ? d : { ...d, ranges: ranges.map((r) => ({ ...r })) }));
    setDirty(true);
  }

  async function handleSave(e) {
    e.preventDefault();
    setSaving(true);
    setMessage({ text: "", kind: "" });
    try {
      const saved = await saveMyHours(days);
      setDays(saved.days);
      setUsingDefault(false);
      setDirty(false);
      setMessage({ text: "Hours saved. Patients now see your new open times.", kind: "success" });
    } catch (err) {
      setMessage({ text: err.message, kind: "error" });
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="card stack" onSubmit={handleSave} aria-labelledby="hours-title">
      <div className="row-between">
        <h2 id="hours-title">Your available hours</h2>
        {zone && <span className="muted">{zoneLabel(zone)}</span>}
      </div>
      <p className="muted">
        Patients can only book times inside these hours. Sessions you already have are kept if you change them.
      </p>
      {usingDefault && (
        <p className="info-banner">
          You haven't set your hours yet, so patients can book you any day from 9 AM to 9 PM. Change them below and save.
        </p>
      )}

      {!days ? (
        <p className="muted">Loading your hours...</p>
      ) : (
        <ul className="hours-list">
          {days.map((d, i) => {
            const on = d.ranges.length > 0;
            const name = DAY_NAMES[d.day] ?? d.day;
            return (
              <li key={d.day} className="hours-day">
                <label className="hours-toggle">
                  <input type="checkbox" checked={on} onChange={(e) => toggleDay(i, e.target.checked)} />
                  <span>{name}</span>
                </label>
                <div className="hours-ranges">
                  {!on && <span className="muted">Not available</span>}
                  {d.ranges.map((r, j) => (
                    <div key={j} className="hours-range">
                      <select value={r.start} aria-label={`${name} block ${j + 1} start`}
                        onChange={(e) => setRange(i, j, "start", e.target.value)}>
                        {TIMES.map((t) => <option key={t} value={t}>{timeLabel(t)}</option>)}
                      </select>
                      <span aria-hidden="true">to</span>
                      <select value={r.end} aria-label={`${name} block ${j + 1} end`}
                        onChange={(e) => setRange(i, j, "end", e.target.value)}>
                        {TIMES.slice(1).map((t) => <option key={t} value={t}>{timeLabel(t)}</option>)}
                      </select>
                      {d.ranges.length > 1 && (
                        <button type="button" className="button ghost small" onClick={() => removeBlock(i, j)}
                          aria-label={`Remove ${name} block ${j + 1}`}>
                          Remove
                        </button>
                      )}
                    </div>
                  ))}
                  {on && (
                    <div className="row-sm">
                      {d.ranges.length < MAX_BLOCKS && (
                        <button type="button" className="link-button" onClick={() => addBlock(i)}>
                          + Add hours (e.g. after a break)
                        </button>
                      )}
                      {!["SATURDAY", "SUNDAY"].includes(d.day) && (
                        <button type="button" className="link-button" onClick={() => copyToWeekdays(i)}>
                          Copy to all weekdays
                        </button>
                      )}
                    </div>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}

      <div className="row align-center">
        <button type="submit" className="button primary" disabled={!days || saving || !dirty}>
          {saving ? "Saving..." : "Save hours"}
        </button>
        {message.text && (
          <p className={message.kind === "error" ? "error-text" : "success-text"} role="status">{message.text}</p>
        )}
      </div>
    </form>
  );
}
