import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import { conflicts, meetingLabel } from "./schedule.js";
import "./style.css";

async function api(path, options) {
  const response = await fetch(path, options);
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    const fallback = {
      401: "Your session has expired. Sign in again.",
      403: "Access denied. Refresh to check your session.",
      413: "Choose a photograph smaller than 2 MiB.",
    };
    throw new Error(
      data.detail ||
        fallback[response.status] ||
        "The request failed. Please try again.",
    );
  }
  return response.status === 204 ? null : response.json();
}
function Masthead({ session, signOut }) {
  return (
    <header>
      <div className="bar">
        <div className="wordmark">
          <span className="monogram" aria-hidden="true">
            A
          </span>
          <span>
            Academic <b>ERP</b>
          </span>
        </div>
        <div className="account">
          {session?.email && (
            <>
              <span>
                {session.role === "ADMIN" ? "Admin" : "Normal User"} ·{" "}
                {session.email}
              </span>
              <button className="quiet" onClick={signOut}>
                Sign out
              </button>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
function Welcome() {
  return (
    <main className="welcome">
      <div className="welcomeCopy">
        <p className="kicker">Faculty affairs</p>
        <h1>
          Faculty
          <br />
          <em>Registry</em>
        </h1>
        <p className="intro">
          Register faculty and coordinate teaching assignments across the
          academic timetable.
        </p>
        <a className="primary signIn" href="/oauth2/authorization/google">
          <span className="g" aria-hidden="true">
            G
          </span>
          Sign in with Google
        </a>
        {new URLSearchParams(location.search).get("login") === "failed" && (
          <p className="error" role="alert">
            Google sign-in could not be completed. Try a verified account.
          </p>
        )}
        <p className="hint">
          Administrators can register faculty. Normal users can browse the
          course catalogue.
        </p>
      </div>
      <figure className="plate">
        <img
          src="/assets/campus.webp"
          alt="Architectural illustration of a university courtyard"
        />
        <figcaption>
          Faculty Registry <span>Academic affairs</span>
        </figcaption>
      </figure>
    </main>
  );
}
function Catalogue({ courses }) {
  return (
    <section>
      <p className="kicker">Academic timetable</p>
      <h1>Course catalogue</h1>
      <p className="intro">
        Weekly teaching slots for the current registration cycle.
      </p>
      <div className="catalogue">
        {courses.map((c) => (
          <article key={c.id}>
            <small>{c.code}</small>
            <h3>{c.name}</h3>
            <ul>
              {c.meetings.map((m, i) => (
                <li key={i}>
                  {meetingLabel(m)} · {m.building}, {m.room}
                </li>
              ))}
            </ul>
          </article>
        ))}
      </div>
    </section>
  );
}
function Registration({ catalog, session }) {
  const [chosen, setChosen] = useState([]);
  const [photo, setPhoto] = useState(null);
  const [preview, setPreview] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [receipt, setReceipt] = useState(null);
  useEffect(() => {
    if (!photo) {
      setPreview("");
      return;
    }
    const url = URL.createObjectURL(photo);
    setPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [photo]);
  const courses = catalog.courses.filter((c) => chosen.includes(c.id));
  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setError("");
    if (!photo || !courses.length) {
      setError("Add a photograph and at least one course.");
      return;
    }
    const fields = new FormData(event.currentTarget);
    const details = Object.fromEntries(
      ["firstName", "lastName", "title", "email"].map((k) => [
        k,
        fields.get(k).trim(),
      ]),
    );
    details.departmentId = Number(fields.get("department"));
    details.courseIds = chosen;
    const body = new FormData();
    body.append(
      "details",
      new Blob([JSON.stringify(details)], { type: "application/json" }),
    );
    body.append("photo", photo);
    setBusy(true);
    try {
      setReceipt(
        await api("/api/faculty", {
          method: "POST",
          headers: { [session.csrfHeader]: session.csrf },
          body,
        }),
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }
  if (receipt)
    return (
      <section className="receipt">
        <p className="kicker">Registration receipt</p>
        <h1>Faculty registered</h1>
        <img
          className="portrait"
          src={"/api/faculty/" + receipt.employeeId + "/photo"}
          alt={"Portrait of " + receipt.name}
        />
        <h2>{receipt.name}</h2>
        <dl>
          <dt>Employee ID</dt>
          <dd>{receipt.employeeId}</dd>
          <dt>Teaching assignments</dt>
          <dd>{receipt.courseCodes.join(", ")}</dd>
        </dl>
        <button
          className="primary"
          onClick={() => {
            setReceipt(null);
            setChosen([]);
            setPhoto(null);
          }}
        >
          Register another faculty member
        </button>
      </section>
    );
  return (
    <section>
      <p className="kicker">Faculty affairs</p>
      <h1>Faculty registration</h1>
      <p className="intro">
        Create an employee record and assign courses for the current teaching
        cycle.
      </p>
      <form onSubmit={submit}>
        <div className="formColumns">
          <div className="panel">
            <h2>Faculty details</h2>
            <div className="fields">
              <label>
                First name
                <input
                  name="firstName"
                  required
                  maxLength="80"
                  autoComplete="given-name"
                />
              </label>
              <label>
                Last name
                <input
                  name="lastName"
                  required
                  maxLength="80"
                  autoComplete="family-name"
                />
              </label>
              <label className="wide">
                Email address
                <input
                  name="email"
                  type="email"
                  required
                  maxLength="254"
                  autoComplete="email"
                />
              </label>
              <label>
                Academic title
                <input
                  name="title"
                  required
                  maxLength="80"
                  placeholder="e.g. Assistant Professor"
                />
              </label>
              <label>
                Department
                <select name="department" defaultValue="" required>
                  <option value="" disabled>
                    Select department
                  </option>
                  {catalog.departments.map((d) => (
                    <option value={d.id} key={d.id}>
                      {d.name}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            <div className="photoRow">
              {preview && (
                <img
                  className="portrait"
                  src={preview}
                  alt="Selected faculty portrait"
                />
              )}
              <label>
                Faculty photograph
                <input
                  type="file"
                  accept="image/png,image/jpeg"
                  required
                  onChange={(e) => {
                    const f = e.target.files[0];
                    setError("");
                    if (
                      f &&
                      (f.size > 2 * 1024 * 1024 ||
                        !["image/jpeg", "image/png"].includes(f.type))
                    ) {
                      setError("Choose a JPEG or PNG up to 2 MiB.");
                      e.target.value = "";
                      setPhoto(null);
                    } else {
                      setPhoto(f);
                    }
                  }}
                />
                <small>JPEG or PNG · Up to 2 MiB · Maximum 4096 × 4096</small>
              </label>
            </div>
          </div>
          <aside className="panel allocation">
            <h2>Teaching assignment</h2>
            <label>
              Add a course
              <select
                value=""
                onChange={(e) => {
                  setChosen([...chosen, Number(e.target.value)]);
                  setError("");
                }}
              >
                <option value="" disabled>
                  Select a course
                </option>
                {catalog.courses.map((c) => {
                  const clash = conflicts(c, courses);
                  const added = chosen.includes(c.id);
                  return (
                    <option
                      key={c.id}
                      value={c.id}
                      disabled={added || !!clash || !c.meetings.length}
                    >
                      {c.code} · {c.name}
                      {added
                        ? " (added)"
                        : clash
                          ? " (overlaps " + clash.code + ")"
                          : !c.meetings.length
                            ? " (unscheduled)"
                            : ""}
                    </option>
                  );
                })}
              </select>
            </label>
            <p className="hint">
              Select at least one course. Overlapping slots are disabled.
            </p>
            <div aria-live="polite">
              {courses.map((c) => (
                <div className="assignment" key={c.id}>
                  <div>
                    <small>{c.code}</small>
                    <strong>{c.name}</strong>
                    <span>{c.meetings.map(meetingLabel).join(" / ")}</span>
                  </div>
                  <button
                    type="button"
                    className="remove"
                    aria-label={"Remove " + c.code}
                    onClick={() =>
                      setChosen(chosen.filter((id) => id !== c.id))
                    }
                  >
                    ×
                  </button>
                </div>
              ))}
            </div>
          </aside>
        </div>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        <div className="formFoot">
          <span>A unique employee ID is issued on registration.</span>
          <button disabled={busy} className="primary">
            {busy ? "Registering…" : "Register faculty"}
          </button>
        </div>
      </form>
    </section>
  );
}
function RegisteredFaculty() {
  const [records, setRecords] = useState(null);
  const [error, setError] = useState("");
  useEffect(() => {
    let active = true;
    api("/api/faculty")
      .then((rows) => { if (active) setRecords(rows); })
      .catch((err) => { if (active) setError(err.message); });
    return () => { active = false; };
  }, []);
  return (
    <section>
      <h1>Registered faculty</h1>
      {error && <p className="error" role="alert">{error}</p>}
      {!records && !error && <p role="status">Loading registrations…</p>}
      {records?.length === 0 && <p>No faculty have been registered yet.</p>}
      <div className="catalogue">
        {records?.map((row) => (
          <article key={row.employeeId}>
            <small>Employee ID {row.employeeId}</small>
            <h3>{row.name}</h3>
            <p>{row.title} · {row.department}</p>
            <p>{row.email}</p>
            <p>Courses: {row.courses || "None assigned"}</p>
            <a href={`/api/faculty/${row.employeeId}/photo`}>View photograph</a>
          </article>
        ))}
      </div>
    </section>
  );
}

function App() {
  const [session, setSession] = useState(null);
  const [catalog, setCatalog] = useState(null);
  const [page, setPage] = useState("records");
  const [error, setError] = useState("");
  useEffect(() => {
    async function load() {
      const s = await api("/api/session");
      setSession(s);
      if (s.role !== "GUEST") setCatalog(await api("/api/catalog"));
    }
    load().catch((e) => setError(e.message));
  }, []);
  async function signOut() {
    try {
      await api("/logout", {
        method: "POST",
        headers: { [session.csrfHeader]: session.csrf },
      });
      location.assign("/");
    } catch (e) {
      setError(e.message);
    }
  }
  let content;
  if (error)
    content = (
      <main role="alert">
        <h2>Unable to load the registry</h2>
        <p>{error}</p>
        <button onClick={() => location.reload()}>Reload</button>
      </main>
    );
  else if (session?.role === "GUEST") content = <Welcome />;
  else if (!catalog) content = <main role="status">Loading registry…</main>;
  else
    content = (
      <main>
        {session.role === "ADMIN" && (
          <nav aria-label="Registry sections">
            {[
              ["records", "Registered faculty"],
              ["register", "Registration"],
              ["catalog", "Course catalogue"],
            ].map(([key, label]) => (
              <button
                key={key}
                aria-current={page === key ? "page" : undefined}
                onClick={() => setPage(key)}
              >
                {label}
              </button>
            ))}
          </nav>
        )}
        {session.role === "ADMIN" && (
          <div hidden={page !== "register"}>
            <Registration catalog={catalog} session={session} />
          </div>
        )}
        {session.role === "ADMIN" && page === "records" && <RegisteredFaculty />}
        {(session.role !== "ADMIN" || page === "catalog") && (
          <Catalogue courses={catalog.courses} />
        )}
      </main>
    );
  return (
    <>
      <Masthead session={session} signOut={signOut} />
      {content}
      <footer>
        <div>
          Academic ERP <span>Faculty affairs</span>
        </div>
      </footer>
    </>
  );
}
createRoot(document.getElementById("root")).render(<App />);
