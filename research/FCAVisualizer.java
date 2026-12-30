import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.Map;

public class FCAVisualizer extends JFrame {
    private static final String[] SONGS = {
        "Bohemian Rhapsody",
        "Stairway to Heaven",
        "Smells Like Teen Spirit",
        "Beat It",
        "Sweet Child O' Mine",
        "Lose Yourself",
        "Don't Stop Believin'",
        "Hotel California"
    };

    private static final String[] ATTRIBUTES = {
        "Rock",
        "Progressive",
        "Guitar-Solo",
        "Vocal-Harmony",
        "Electronic",
        "Hip-Hop",
        "Pop",
        "Iconic-Riff"
    };

    // Matrix mapping songs to their attributes
    private static final boolean[][] BINARY_MATRIX = {
        {true,  true,  true,  true,  false, false, false, true},  // Bohemian Rhapsody
        {true,  true,  true,  true,  false, false, false, true},  // Stairway to Heaven
        {true,  false, true,  false, false, false, false, true},  // Smells Like Teen Spirit
        {true,  false, true,  false, true,  false, true,  true},  // Beat It
        {true,  false, true,  false, false, false, false, true},  // Sweet Child O' Mine
        {false, false, false, false, true,  true,  false, false}, // Lose Yourself
        {true,  false, false, true,  false, false, true,  false}, // Don't Stop Believin'
        {true,  false, true,  true,  false, false, false, true}   // Hotel California
    };

    public FCAVisualizer() {
        setTitle("Music Genre Concept Lattice");
        setSize(1000, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        add(new LatticePanel());
    }

    class LatticePanel extends JPanel {
        private Map<Set<Integer>, Set<Integer>> concepts;
        private Map<Set<Integer>, Point2D> conceptPositions;

        public LatticePanel() {
            concepts = generateConcepts();
            conceptPositions = layoutConcepts();
        }

        private Map<Set<Integer>, Set<Integer>> generateConcepts() {
            Map<Set<Integer>, Set<Integer>> result = new HashMap<>();
            
            // Add bottom concept (empty set)
            result.put(new HashSet<>(), computeAttributes(new HashSet<>()));
            
            // Add concepts for individual objects
            for (int i = 0; i < SONGS.length; i++) {
                Set<Integer> extent = new HashSet<>();
                extent.add(i);
                result.put(extent, computeAttributes(extent));
            }

            return result;
        }

        private Set<Integer> computeAttributes(Set<Integer> objects) {
            Set<Integer> attrs = new HashSet<>();
            if (objects.isEmpty()) {
                for (int j = 0; j < ATTRIBUTES.length; j++) {
                    attrs.add(j);
                }
                return attrs;
            }

            // Initialize with all attributes
            for (int j = 0; j < ATTRIBUTES.length; j++) {
                boolean includeAttr = true;
                for (int obj : objects) {
                    if (!BINARY_MATRIX[obj][j]) {
                        includeAttr = false;
                        break;
                    }
                }
                if (includeAttr) {
                    attrs.add(j);
                }
            }
            return attrs;
        }

        private Map<Set<Integer>, Point2D> layoutConcepts() {
            Map<Set<Integer>, Point2D> positions = new HashMap<>();
            java.util.List<Set<Integer>> conceptList = new ArrayList<>(concepts.keySet());
            
            // Sort concepts by size for layered layout
            conceptList.sort((a, b) -> Integer.compare(b.size(), a.size()));
            
            // Improved layered layout
            int layers = conceptList.size();
            double layerHeight = 700.0 / (layers + 1);
            
            for (int i = 0; i < conceptList.size(); i++) {
                Set<Integer> concept = conceptList.get(i);
                double x = 500 + (Math.random() - 0.5) * 400; // More spread horizontally
                double y = 50 + i * layerHeight;
                positions.put(concept, new Point2D.Double(x, y));
            }
            
            return positions;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Draw edges first
            g2.setColor(Color.LIGHT_GRAY);
            for (Set<Integer> concept : concepts.keySet()) {
                Point2D pos = conceptPositions.get(concept);
                for (Set<Integer> other : concepts.keySet()) {
                    if (concept != other && isDirectSuper(concept, other)) {
                        Point2D otherPos = conceptPositions.get(other);
                        g2.draw(new Line2D.Double(pos, otherPos));
                    }
                }
            }

            // Draw nodes and labels
            g2.setFont(new Font("Arial", Font.PLAIN, 12));
            for (Map.Entry<Set<Integer>, Point2D> entry : conceptPositions.entrySet()) {
                Point2D pos = entry.getValue();
                
                // Draw node
                g2.setColor(Color.WHITE);
                g2.fillOval((int)pos.getX() - 6, (int)pos.getY() - 6, 12, 12);
                g2.setColor(Color.BLACK);
                g2.drawOval((int)pos.getX() - 6, (int)pos.getY() - 6, 12, 12);
                
                // Draw song names
                Set<Integer> extent = entry.getKey();
                if (!extent.isEmpty()) {
                    StringBuilder label = new StringBuilder();
                    for (int obj : extent) {
                        if (label.length() > 0) label.append("\n");
                        label.append(SONGS[obj]);
                    }
                    
                    String[] lines = label.toString().split("\n");
                    g2.setColor(Color.BLACK);
                    for (int i = 0; i < lines.length; i++) {
                        g2.drawString(lines[i], (int)pos.getX() + 10, (int)pos.getY() + i * 15);
                    }
                }
                
                // Draw genre/attributes
                Set<Integer> intent = concepts.get(extent);
                if (intent != null && !intent.isEmpty()) {
                    StringBuilder attrLabel = new StringBuilder();
                    for (int attr : intent) {
                        if (attrLabel.length() > 0) attrLabel.append(", ");
                        attrLabel.append(ATTRIBUTES[attr]);
                    }
                    g2.setColor(Color.BLUE);
                    g2.drawString(attrLabel.toString(), (int)pos.getX() + 10, (int)pos.getY() - 10);
                }
            }
        }

        private boolean isDirectSuper(Set<Integer> a, Set<Integer> b) {
            return a.containsAll(b) && a.size() == b.size() + 1;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new FCAVisualizer().setVisible(true);
        });
    }
}
