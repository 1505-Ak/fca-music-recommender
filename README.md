# FCA music recommender

Recovered Java service from Anulome Kishore’s Manchester dissertation project. The source under `src/` is the version pasted into the May 2025 conversation “FCA4J Command Execution”. Its original package is preserved. This is a partial recovery. The final submission, original lattice, UI, controllers, build configuration and evaluation data have not been verified or recovered.

The service maps tracks to the union of their concept attributes. Search takes the first title containing the query, includes that title, then filters by Jaccard similarity (50% by default). Recommendations exclude the matched title and rank up to ten other songs. The graph is loaded but does not determine ranking in this version. Ambiguous matches and ties can depend on map iteration order.

## Try the recovered service

The example directory contains a new synthetic three-track fixture and four regression checks. These do not reproduce the dissertation findings. With JDK 21 and curl, run from the repository root on macOS or Linux.

```sh
mkdir -p lib classes
base=https://repo.maven.apache.org/maven2
curl -fsSL "$base/org/json/json/20240303/json-20240303.jar" -o lib/json.jar
curl -fsSL "$base/javax/annotation/javax.annotation-api/1.3.2/javax.annotation-api-1.3.2.jar" -o lib/annotations.jar
curl -fsSL "$base/org/springframework/spring-context/5.3.31/spring-context-5.3.31.jar" -o lib/spring-context.jar
javac -cp 'lib/*' -d classes src/fr/lirmm/fca4j/main/*.java example/SmokeTest.java
(cd example && java -cp '../classes:../lib/*' SmokeTest)
```

The last line should read `All four checks passed`. The service reads sub_lattice.json and sub_graph.dot from the working directory.
