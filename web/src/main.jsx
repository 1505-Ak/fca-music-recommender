import React, { useState, useEffect, useMemo } from "react";
import { createRoot } from "react-dom/client";
import {
  forceSimulation,
  forceLink,
  forceManyBody,
  forceCenter,
  forceCollide,
} from "d3";
import "./style.css";

const label = (s) => s.title + " · " + s.artist;
async function api(path, body) {
  const res = await fetch(
    "/api/" + path,
    body
      ? {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(body),
        }
      : {},
  );
  if (!res.ok)
    throw Error(
      res.status === 409
        ? "That song is already in the catalogue."
        : res.status === 400
          ? "Enter a title, artist and 1–11 distinct tags."
          : "Could not reach the search service. Please retry.",
    );
  return res.json();
}
function Diagram({ data, onPick }) {
  const graph = useMemo(() => {
    const nodes = data.nodes.map((_, i) => ({ id: i })),
      links = data.links.map((l) => ({ ...l }));
    forceSimulation(nodes)
      .force("link", forceLink(links).distance(92))
      .force("charge", forceManyBody().strength(-310))
      .force("center", forceCenter(0, 0))
      .force("space", forceCollide(30))
      .stop()
      .tick(220);
    const xs = nodes.map((n) => n.x),
      ys = nodes.map((n) => n.y);
    return {
      nodes,
      links,
      box: [
        Math.min(...xs) - 48,
        Math.min(...ys) - 48,
        Math.max(...xs) - Math.min(...xs) + 96,
        Math.max(...ys) - Math.min(...ys) + 96,
      ].join(" "),
    };
  }, [data]);
  const [selected, select] = useState(0);
  const active = data.nodes[selected] || data.nodes[0];
  if (!active) return null;
  return (
    <section>
      <svg viewBox={graph.box} aria-label="Interactive graph">
        {graph.links.map(({ source: a, target: b }, i) => (
          <line
            key={i}
            x1={a.x}
            y1={a.y}
            x2={b.x}
            y2={b.y}
            stroke={
              a.id === selected || b.id === selected ? "#90edbb" : "#52615d"
            }
            strokeWidth="2"
          />
        ))}
        {graph.nodes.map(({ id, x, y }) => (
          <g
            role="button"
            tabIndex="0"
            aria-label={data.nodes[id].name}
            key={id}
            onClick={() => select(id)}
            onKeyDown={(e) => {
              if (e.key === "Enter") select(id);
            }}
            transform={"translate(" + x + " " + y + ")"}
          >
            <circle r="20" fill={id === selected ? "#a3efca" : "#344b44"} />
            <text
              textAnchor="middle"
              dy="5"
              fill={id === selected ? "black" : "white"}
            >
              {id + 1}
            </text>
            <title>{data.nodes[id].name}</title>
          </g>
        ))}
      </svg>
      <h3>{active.name}</h3>
      <p>{active.info}</p>
      <div className="chips">
        {active.songs.map((s) => (
          <button key={label(s)} onClick={() => onPick(s)}>
            {s.title}
          </button>
        ))}
      </div>
    </section>
  );
}
function App() {
  const [songs, setSongs] = useState([]),
    [q, setQ] = useState("Believer"),
    [min, setMin] = useState(30),
    [mode, modeSet] = useState("Matches"),
    [results, setResults] = useState([]),
    [graph, setGraph] = useState(null),
    [error, err] = useState(""),
    [busy, wait] = useState(false);
  const [recent, remember] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem("recent") || "[]");
    } catch {
      return [];
    }
  });
  const reload = () => api("songs").then(setSongs);
  useEffect(() => {
    reload().catch((e) => err(e.message));
  }, []);
  useEffect(() => {
    let valid = true;
    setGraph(null);
    err("");
    if (!songs.length) return;
    if (mode === "Concepts") {
      api("lattice")
        .then((g) => {
          if (valid)
            setGraph({
              ...g,
              nodes: g.nodes.map((n) => ({
                name: n.intent.join(" + ") || "All songs",
                info: n.extent.length + " matching tracks",
                songs: n.extent.map((i) => songs[i]).filter(Boolean),
              })),
            });
        })
        .catch((e) => valid && err(e.message));
    } else if (q.trim()) {
      api("search?query=" + encodeURIComponent(q.trim()) + "&overlap=" + min)
        .then((r) => {
          if (valid) setResults(r);
        })
        .catch((e) => valid && err(e.message));
    } else setResults([]);
    return () => {
      valid = false;
    };
  }, [songs, q, min, mode]);
  function pick(s) {
    const l = label(s);
    setQ(l);
    modeSet("Matches");
    const next = [l, ...recent.filter((x) => x !== l)].slice(0, 4);
    remember(next);
    localStorage.setItem("recent", JSON.stringify(next));
  }
  async function add(e) {
    e.preventDefault();
    wait(true);
    err("");
    const f = Object.fromEntries(new FormData(e.currentTarget));
    try {
      const s = await api("add", {
        ...f,
        tags: f.tags
          .split(",")
          .map((x) => x.trim())
          .filter(Boolean),
      });
      await reload();
      pick(s);
    } catch (e) {
      err(e.message);
    } finally {
      wait(false);
    }
  }
  const network = useMemo(() => {
    const nodes = results.map((r) => ({
        name: r.song.title,
        info: r.song.tags.join(" · "),
        songs: [r.song],
      })),
      links = [];
    results.forEach(({ song: a }, i) =>
      results.slice(i + 1).forEach(({ song: b }, j) => {
        const common = a.tags.filter((t) => b.tags.includes(t)).length;
        if (
          common > 0 &&
          100 * common >= min * (a.tags.length + b.tags.length - common)
        )
          links.push({ source: i, target: i + j + 1 });
      }),
    );
    return { nodes, links };
  }, [results, min]);
  const home = mode === "Matches" || mode === "Network";
  return (
    <main>
      <header>
        <b>◈　FCA / Music Search</b>
        <span>{songs.length} tracks · Sample catalogue</span>
      </header>
      <h1>
        {home
          ? "Find similar music"
          : mode === "Concepts"
            ? "Concept explorer"
            : "Add a song"}
      </h1>
      <nav>
        {["Matches", "Network", "Concepts", "Add song"].map((m) => (
          <button key={m} aria-pressed={m === mode} onClick={() => modeSet(m)}>
            {m}
          </button>
        ))}
      </nav>
      {error && <p role="alert">{error}</p>}
      {home && (
        <>
          <div className="filters">
            <input
              type="search"
              aria-label="Search tracks"
              value={q}
              onChange={(e) => setQ(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter" && results[0]) pick(results[0].song);
              }}
              placeholder="Song or artist"
            />
            <label>
              Minimum overlap · {min}%
              <input
                type="range"
                value={min}
                onChange={(e) => setMin(+e.target.value)}
              />
            </label>
          </div>
          <div className="chips">
            {songs
              .filter((s) => label(s).toLowerCase().includes(q.toLowerCase()))
              .map((s) => (
                <button key={label(s)} onClick={() => pick(s)}>
                  {label(s)}
                </button>
              ))}
          </div>
          {results.length ? (
            <>
              <h2>{results[0].song.title}</h2>
              <p>
                {results[0].song.artist}　/　{results[0].song.tags.join(" · ")}
              </p>
              {mode === "Matches" ? (
                <>
                  <p>Jaccard score = shared tags ÷ all distinct tags</p>
                  {results.length === 1 && (
                    <p>
                      No matches at this threshold. Try lowering the overlap.
                    </p>
                  )}
                  {results.slice(1).map((r) => (
                    <button
                      className="track"
                      key={r.id}
                      onClick={() => pick(r.song)}
                    >
                      <div>
                        <strong>{r.song.title}</strong>
                        <small>{r.song.artist}</small>
                      </div>
                      <span>{r.shared.join(" · ") || "No shared tags"}</span>
                      <b>{Math.round(100 * r.score)}%</b>
                    </button>
                  ))}
                </>
              ) : (
                <>
                  <p>
                    Select a node to inspect a track. Lines show shared tags
                    meeting the threshold.
                  </p>
                  <Diagram key={q + min} data={network} onPick={pick} />
                </>
              )}
            </>
          ) : (
            <p>
              {q ? "No matching song or artist." : "Select a track to begin."}
            </p>
          )}
          {recent.length > 0 && (
            <>
              <h3>Recently viewed</h3>
              <div className="chips">
                {recent.map((l) => (
                  <button onClick={() => setQ(l)} key={l}>
                    {l}
                  </button>
                ))}
              </div>
            </>
          )}
        </>
      )}
      {mode === "Concepts" && (
        <>
          <p>
            Each node groups songs by common tags. Lines connect broader and
            narrower groups. Select a node to explore its songs.
          </p>
          {graph && <Diagram data={graph} onPick={pick} />}
        </>
      )}
      {mode === "Add song" && (
        <form onSubmit={add}>
          {[
            ["title", "Song title"],
            ["artist", "Artist"],
            ["tags", "Genre tags, separated by commas"],
          ].map(([k, l]) => (
            <label key={k}>
              {l}
              <input name={k} maxLength={k === "tags" ? 400 : 100} required />
            </label>
          ))}
          <button disabled={busy} className="save">
            Save song
          </button>
        </form>
      )}
    </main>
  );
}
createRoot(document.getElementById("root")).render(<App />);
