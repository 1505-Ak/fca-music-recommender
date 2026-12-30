import fr.lirmm.fca4j.main.FCASearchSuggestService;
import java.util.List;

public class SmokeTest {
    public static void main(String[] args) throws Exception {
        var service = new FCASearchSuggestService();
        service.init();
        if (!service.search("harbour").equals(List.of("Harbour", "Dawn"))
            || !service.search("Harbour", 51).equals(List.of("Harbour"))
            || !service.recommend("Harbour").equals(List.of("Dawn", "Pulse"))
            || !service.search("missing").isEmpty())
            throw new AssertionError("Unexpected search or ranking result");
        System.out.println("All four checks passed");
    }
}
