import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URI;  
import java.io.IOException;
import java.util.*;
import org.json.*;

public class MusicFetcher {
    private static final String MUSICBRAINZ_API_URL = "https://musicbrainz.org/ws/2/";

    public static void main(String[] args) {
        String artistName = "Imagine Dragons";  // Change artist name as needed

        try {
            String artistID = fetchArtistID(artistName);
            if (artistID == null) {
                System.out.println("Artist not found.");
                return;
            }

            System.out.println("\nFetching albums...");
            List<String> albumIDs = fetchAlbums(artistID);

            System.out.println("\nFetching songs and genres...");
            Map<String, List<String>> songGenreMap = fetchSongsAndGenres(albumIDs);

            System.out.println("\nSongs and their genres:");
            for (Map.Entry<String, List<String>> entry : songGenreMap.entrySet()) {
                System.out.println("- " + entry.getKey() + " | Genres: " + entry.getValue());
            }

        } catch (Exception e) {
            System.err.println("Error occurred: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /** Fetch Artist ID from MusicBrainz API */
    public static String fetchArtistID(String artistName) throws Exception {
        String query = "artist/?query=" + artistName.replace(" ", "%20") + "&fmt=json";
        JSONObject jsonResponse = getJsonResponse(MUSICBRAINZ_API_URL + query);
        JSONArray artists = jsonResponse.optJSONArray("artists");

        if (artists != null && artists.length() > 0) {
            JSONObject artist = artists.getJSONObject(0);
            String artistID = artist.getString("id");
            System.out.println("Artist Found: " + artist.getString("name"));
            return artistID;
        }
        return null;
    }

    /** Fetch Album IDs */
    public static List<String> fetchAlbums(String artistID) throws Exception {
        List<String> albumIDs = new ArrayList<>();
        String query = "release-group/?artist=" + artistID + "&type=album&fmt=json";
        JSONObject jsonResponse = getJsonResponse(MUSICBRAINZ_API_URL + query);
        JSONArray releaseGroups = jsonResponse.optJSONArray("release-groups");

        if (releaseGroups != null) {
            for (int i = 0; i < releaseGroups.length(); i++) {
                JSONObject album = releaseGroups.getJSONObject(i);
                albumIDs.add(album.getString("id"));
                System.out.println("- " + album.getString("title"));
            }
        }
        return albumIDs;
    }

    /** Fetch Songs and Genres */
    public static Map<String, List<String>> fetchSongsAndGenres(List<String> albumIDs) throws Exception {
        Map<String, List<String>> songGenreMap = new HashMap<>();

        for (String albumID : albumIDs) {
            String query = "release/?release-group=" + albumID + "&inc=recordings+tags&fmt=json";
            JSONObject jsonResponse = getJsonResponse(MUSICBRAINZ_API_URL + query);

            // Respect API rate limits (sleep for 1 second)
            Thread.sleep(1000);

            JSONArray releases = jsonResponse.optJSONArray("releases");
            if (releases == null) continue;

            for (int i = 0; i < releases.length(); i++) {
                JSONObject release = releases.getJSONObject(i);
                JSONArray mediaArray = release.optJSONArray("media");
                if (mediaArray == null) continue;

                for (int j = 0; j < mediaArray.length(); j++) {
                    JSONObject media = mediaArray.getJSONObject(j);
                    JSONArray tracks = media.optJSONArray("tracks");
                    if (tracks == null) continue;

                    for (int k = 0; k < tracks.length(); k++) {
                        JSONObject track = tracks.getJSONObject(k);
                        String songTitle = track.optString("title", "Unknown Track");
                        List<String> genres = new ArrayList<>();

                        // Fetch genres from track recording
                        if (track.has("recording")) {
                            JSONObject recording = track.getJSONObject("recording");
                            if (recording.has("tags")) {
                                JSONArray tags = recording.getJSONArray("tags");
                                for (int t = 0; t < tags.length(); t++) {
                                    genres.add(tags.getJSONObject(t).getString("name"));
                                }
                            }
                        }

                        songGenreMap.put(songTitle, genres);
                    }
                }
            }
        }
        return songGenreMap;
    }

    /** Make HTTP request and return JSON response */
    public static JSONObject getJsonResponse(String urlString) throws Exception {
        URI uri = new URI(urlString);  
        URL url = uri.toURL();        
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");

        // Use a valid User-Agent with your email
        conn.setRequestProperty("User-Agent", "MusicFetcher/1.0 (your-email@example.com)");

        int responseCode = conn.getResponseCode();
        if (responseCode == 503) {
            System.err.println("Server temporarily unavailable. Retrying after 5 seconds...");
            Thread.sleep(5000); // Wait 5 seconds and retry
            return getJsonResponse(urlString);
        } else if (responseCode != 200) {
            throw new IOException("Server returned HTTP response code: " + responseCode + " for URL: " + urlString);
        }

        BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        String inputLine;
        StringBuilder content = new StringBuilder();
        while ((inputLine = in.readLine()) != null) {
            content.append(inputLine);
        }
        in.close();
        conn.disconnect();

        return new JSONObject(content.toString());
    }
}
