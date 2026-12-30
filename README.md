# Formal Concept Analysis-Search Engine

A music retrieval research project by Anulome Kishore. Choose a track, adjust the minimum tag overlap and explore which songs are related and why.

[![Context-aware music search](media/title.png)](media/research-demo.mp4)

[Download the original prototype walkthrough and research presentation](media/research-demo.mp4)

## Run locally

Install JDK 21 and Node.js 22.12+ with npm. The Maven wrapper and npm download dependencies on first build. From the repository root on macOS or Linux run

```sh
./run.sh
```

Open http://127.0.0.1:8091 once Spring starts. On Windows run these commands from PowerShell.

```powershell
cd web
npm ci
npm run build
cd ..
.\mvnw.cmd clean package
java -jar target/search-1.0.jar
```

For subsequent runs use `java -jar target/search-1.0.jar`. The server binds to loopback by default. This is a single-user local application with no authentication. Keep it local.

## Explore

1. Search for Believer and raise the slider to 100%. Demons shares all three sample tags.
2. Switch to Network to inspect connections between tracks. Choose a numbered node, then a song to make it the new query.
3. Open Concepts to browse the attribute-object concept hierarchy. Broader tag sets and their refinements are connected by cover relations.
4. Add a title, artist and comma-separated tags. The service updates the index immediately and stores the catalogue in catalogue.json in the working directory. Use a separate file with `java -Dcatalogue=/absolute/path/to/new.json -jar target/search-1.0.jar`.

## Research and implementation

The research compared FCA–Jaccard retrieval with cosine similarity on 200 songs by Imagine Dragons and The Soup Dragons. Peak F1 was 0.831 at a threshold of 0.37 for FCA–Jaccard and 0.806 at 0.05 for cosine. Cosine achieved higher precision–recall area (0.885 versus 0.816). These are historical measurements. The bundled 12-track illustrative catalogue uses manually assigned tags and cannot reproduce those results.

The React/Vite interface uses D3 for the network and concept views. The Spring Boot service computes Jaccard similarity as the size of the shared tag set divided by the size of the union. Search includes the seed first, then matching tracks in descending score order. Ties retain catalogue order.

This runnable edition reconstructs the prototype from research notes and recovered code. The incremental update is HERMES-inspired. It intersects each existing closed intent with the incoming tag set, merges extents for new intersections, and adds the song to matching extents. The concept endpoint projects the result onto song and tag introducers and calculates cover edges on demand. It does not claim identity with the original HERMES implementation or its benchmarks. The complete intersection family can grow exponentially with the tag vocabulary. Use small catalogues.

| HTTP request | Result |
| --- | --- |
| GET /api/songs | Catalogue in insertion order |
| GET /api/search?query=Believer&overlap=50 | Seed, scores and shared tags |
| GET /api/lattice | AOC nodes with tag sets, song indices and cover edges |
| POST /api/add | JSON with title, artist and tags (array of 1–11 strings) |

## Verification and provenance

Run `./mvnw test` to check closure, extents, threshold filtering, duplicate handling and persistence. Run `npm run build` in web to verify the client build. The production JAR embeds the compiled frontend.

The active application lives in src/main and web. The recovered Java service under src/fr, the example fixture and earlier experiments under research are retained separately for reference. The video shows the earlier prototype. The reconstructed interface has a different layout.
