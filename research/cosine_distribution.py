import json
import pandas as pd
import numpy as np
import matplotlib.pyplot as plt
import seaborn as sns
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

class MusicGenreTester:
    def __init__(self, json_file="processed_music_csv.json"):
        """Load preprocessed dataset"""
        with open(json_file, "r") as f:
            self.song_genre_map = json.load(f)

    def compute_similarity_matrix(self, num_songs=1000):
        """Compute cosine similarity for N songs"""
        df = pd.DataFrame(list(self.song_genre_map.items()), columns=["title", "genre"])

        # Ensure genre values are strings
        df["genre"] = df["genre"].apply(lambda x: ", ".join(x) if isinstance(x, list) else str(x))
        df["genre"] = df["genre"].fillna("Unknown")

        # Select first N songs
        df_sample = df.head(num_songs)

        # Compute TF-IDF similarity
        vectorizer = TfidfVectorizer(stop_words="english")
        genre_matrix = vectorizer.fit_transform(df_sample["genre"])
        cosine_sim = cosine_similarity(genre_matrix)

        return df_sample["title"], cosine_sim

    def plot_similarity_distribution(self, num_songs=10000):
        """Plot similarity score distribution"""
        song_titles, cosine_sim = self.compute_similarity_matrix(num_songs)

        # Extract only the upper triangle (excluding diagonal)
        similarity_scores = cosine_sim[np.triu_indices_from(cosine_sim, k=1)]

        # Plot distribution
        plt.figure(figsize=(8, 6))
        sns.histplot(similarity_scores, bins=30, kde=True, color="blue")
        plt.title(f"Distribution of Similarity Scores for {num_songs} Songs")
        plt.xlabel("Cosine Similarity Score")
        plt.ylabel("Frequency")
        plt.show()

if __name__ == "__main__":
    tester = MusicGenreTester()
    
    # Run similarity computation and plot
    tester.plot_similarity_distribution(num_songs=10000)
