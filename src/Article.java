import java.util.*;

public class Article {
    public String uuid;
    public String url;
    public int ord_in_thread;
    public String parent_url;
    public String author;
    public String published;
    public String title;
    public String text;
    public String highlightText;
    public String highlightTitle;
    public String highlightThreadTitle;
    public String language;
    public String sentiment;
    public List<String> categories = new ArrayList<>();
    public List<String> external_links = new ArrayList<>();
    public List<String> external_images = new ArrayList<>();
    public Entities entities = new Entities();

    public static class Entities {
        public List<Person> persons = new ArrayList<>();
        public List<Organization> organizations = new ArrayList<>();
        public List<Location> locations = new ArrayList<>();
    }

    public static class Person {
        public String name;
        public String sentiment;
    }

    public static class Organization {
        public String name;
        public String sentiment;
    }

    public static class Location {
        public String name;
        public String sentiment;
    }

    @Override
    public String toString() {
        return uuid + " " + title;
    }
}

