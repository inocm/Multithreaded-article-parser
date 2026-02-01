import java.io.*;
import java.util.*;
import java.util.concurrent.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.*;
import jdk.jfr.Category;
import java.nio.file.Files;
import java.nio.file.Path;


public class Tema1 {
    public static void main(String[] args) {
        int numberThreads = Integer.parseInt(args[0]);
        System.out.println(numberThreads);
        String articlesFile = args[1];
        String auxiliaryFile = args[2];
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        // Stocam path-urile articolelor
        List<String> articlePaths = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(articlesFile))) {
            int numberArticles = Integer.parseInt(br.readLine().trim());
            for (int i = 0; i < numberArticles; i++) {
                String path = br.readLine().trim().replace("../../articles/", "../checker/input/articles/");
                articlePaths.add(path);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Citim fisierele auxiliare
        String languagesFile = null;
        String categoriesFile = null;
        String linkingWordsFile = null;
        try (BufferedReader br = new BufferedReader(new FileReader(auxiliaryFile))) {
            br.readLine();
            languagesFile = br.readLine().trim().replace("../../files/", "../checker/input/files/");
            System.out.println(languagesFile);
            categoriesFile = br.readLine().trim().replace("../../files/", "../checker/input/files/");
            System.out.println(categoriesFile);
            linkingWordsFile = br.readLine().trim().replace("../../files/", "../checker/input/files/");
            System.out.println(linkingWordsFile);
        } catch (IOException e) {
            System.out.println("Eroare la citirea fisierului auxiliar: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        // Stocam limbile
        List<String> languagesList = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(languagesFile))) {
            int numberLanguages = Integer.parseInt(br.readLine().trim());
            for (int i = 0; i < numberLanguages; i++) {
                languagesList.add(br.readLine().trim());
            }
        } catch (IOException e) {
            System.out.println("Eroare la citirea fisierului cu articole: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        // Stocam categoriile
        List<String> categoriesList = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(categoriesFile))) {
            int numberCategories = Integer.parseInt(br.readLine().trim());
            for (int i = 0; i < numberCategories; i++) {
                categoriesList.add(br.readLine().trim());
            }
        } catch (IOException e) {
            System.out.println("Eroare la citirea fisierului cu articole: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        // Stocam linkingWords
        Set<String> linkingWordsList = new HashSet<>();
        try (BufferedReader br = new BufferedReader(new FileReader(linkingWordsFile))) {
            int numberLinkingWords = Integer.parseInt(br.readLine().trim());
            for (int i = 0; i < numberLinkingWords; i++) {
                linkingWordsList.add(br.readLine().trim());
            }
        } catch (IOException e) {
            System.out.println("Eroare la citirea fisierului cu articole: " + e.getMessage());
            e.printStackTrace();
            return;
        }


        CyclicBarrier barrier = new CyclicBarrier(numberThreads);
        List<Article> allArticles = Collections.synchronizedList(new ArrayList<>());

        Thread[] threads = new Thread[numberThreads];

        int totalPaths = articlePaths.size();

        ConcurrentHashMap<String, Article> titleMap = new ConcurrentHashMap<>();
        ConcurrentHashMap<String, Article> uuidMap  = new ConcurrentHashMap<>();
        Set<Article> duplicates = ConcurrentHashMap.newKeySet();

        Map<String, Set<String>> categoryMap = new ConcurrentHashMap<>();
        Map<String, Set<String>> languageMap = new ConcurrentHashMap<>();
        Map<String, Set<String>> wordToArticles = new ConcurrentHashMap<>();

        Comparator<Article> comparator = (a1, a2) -> {
            int cmp = a2.published.compareTo(a1.published);
            if (cmp != 0) return cmp;
            return a1.uuid.compareTo(a2.uuid);
        };

        for (int t = 0; t < numberThreads; t++) {
            int threadId = t;
            threads[t] = new Thread(() -> {

                // Citirea fisierelor JSON
                int start1 = threadId * totalPaths / numberThreads;
                int end1 = Math.min((threadId + 1) * totalPaths / numberThreads, totalPaths);
                for (int i = start1; i < end1; i++) {
                    String path = articlePaths.get(i);
                    try {
                        File jsonFile = new File(path);
                        List<Article> articles = mapper.readValue(jsonFile, new TypeReference<List<Article>>() {});
                        allArticles.addAll(articles);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Eliminarea duplicatelor
                int totalArticles = allArticles.size();

                int start2 = threadId * totalArticles / numberThreads;
                int end2 = Math.min((threadId + 1) * totalArticles / numberThreads, totalArticles);
                for (int i = start2; i < end2; i++) {
                    Article a = allArticles.get(i);

                    Article prevTitle = titleMap.putIfAbsent(a.title, a);
                    if (prevTitle != null) {
                        duplicates.add(a);
                        duplicates.add(prevTitle);
                    }

                    Article prevUUID = uuidMap.putIfAbsent(a.uuid, a);
                    if (prevUUID != null) {
                        duplicates.add(a);
                        duplicates.add(prevUUID);
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }


                if (threadId == 0) {
                    allArticles.removeIf(duplicates::contains);
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                int totalArticlesNoDuplicates = allArticles.size();

                // Generarea fisierelor pe categorii
                int totalCategories = categoriesList.size();
                int start3 = threadId * totalCategories / numberThreads;
                int end3 = Math.min((threadId + 1) * totalCategories / numberThreads, totalCategories);
                for (int i = start3; i < end3; i++) {
                    String category = categoriesList.get(i);
                    categoryMap.putIfAbsent(category, new ConcurrentSkipListSet<>());
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }


                int start4 = threadId * totalArticlesNoDuplicates / numberThreads;
                int end4 = Math.min((threadId + 1) * totalArticlesNoDuplicates / numberThreads, totalArticlesNoDuplicates);

                for (int i = start4; i < end4; i++) {
                    Article article = allArticles.get(i);
                    for (String cat : article.categories) {
                        Set<String> uuids = categoryMap.get(cat);
                        if (uuids != null) {
                            uuids.add(article.uuid);
                        }
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                List<Map.Entry<String, Set<String>>> categoryEntries = new ArrayList<>(categoryMap.entrySet());
                int totalCategoryEntries = categoryEntries.size();
                int start5 = threadId * totalCategoryEntries / numberThreads;
                int end5 = Math.min((threadId + 1) * totalCategoryEntries / numberThreads, totalCategoryEntries);

                for (int i = start5; i < end5; i++) {
                    Map.Entry<String, Set<String>> entry = categoryEntries.get(i);
                    String category = entry.getKey();
                    Set<String> uuids = entry.getValue();

                    if (!uuids.isEmpty()) {
                        String filename = normalizeCategoryName(category) + ".txt";
                        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filename))) {
                            for (String uuid : uuids) {
                                bw.write(uuid);
                                bw.newLine();
                            }
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Generarea fisierelor pe limbi
                int totalLanguages = languagesList.size();
                int start6 = threadId * totalLanguages / numberThreads;
                int end6 = Math.min((threadId + 1) * totalLanguages / numberThreads, totalLanguages);
                for (int i = start6; i < end6; i++) {
                    String language = languagesList.get(i);
                    languageMap.putIfAbsent(language, new ConcurrentSkipListSet<>());
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                int start7 = threadId * totalArticlesNoDuplicates / numberThreads;
                int end7 = Math.min((threadId + 1) * totalArticlesNoDuplicates / numberThreads, totalArticlesNoDuplicates);

                for (int i = start7; i < end7; i++) {
                    Article article = allArticles.get(i);
                    String lang = article.language;
                    Set<String> uuids = languageMap.get(lang);
                    if (uuids != null) {
                        uuids.add(article.uuid);
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                List<Map.Entry<String, Set<String>>> languageEntries = new ArrayList<>(languageMap.entrySet());
                int totalLanguageEntries = languageEntries.size();
                int start8 = threadId * totalLanguageEntries / numberThreads;
                int end8 = Math.min((threadId + 1) * totalLanguageEntries / numberThreads, totalLanguageEntries);

                for (int i = start8; i < end8; i++) {
                    Map.Entry<String, Set<String>> entry = languageEntries.get(i);
                    String language = entry.getKey();
                    Set<String> uuids = entry.getValue();

                    if (!uuids.isEmpty()) {
                        String filename = language + ".txt";
                        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filename))) {
                            for (String uuid : uuids) {
                                bw.write(uuid);
                                bw.newLine();
                            }
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Sortarea array-ului cu articole
                int segmentSize = (int) Math.ceil((double) totalArticlesNoDuplicates / numberThreads);
                int startSegment = threadId * segmentSize;
                int endSegment = Math.min(startSegment + segmentSize, totalArticlesNoDuplicates);

                Collections.sort(allArticles.subList(startSegment, endSegment), comparator);

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                int mergeStep = 1;
                while (mergeStep < numberThreads) {
                    try {
                        barrier.await();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                    if (threadId % (mergeStep * 2) == 0) {
                        int leftStart = threadId * segmentSize;
                        int leftEnd = Math.min(leftStart + segmentSize * mergeStep, totalArticlesNoDuplicates);
                        int rightStart = leftEnd;
                        int rightEnd = Math.min(rightStart + segmentSize * mergeStep, totalArticlesNoDuplicates);

                        if (rightStart < rightEnd) {
                            mergeList(allArticles, leftStart, leftEnd - 1, rightEnd - 1, comparator);
                        }
                    }
                    mergeStep *= 2;
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }

                // Sortarea array-ului de articole dupa limba
                int start10 = threadId * totalArticlesNoDuplicates / numberThreads;
                int end10 = Math.min((threadId + 1) * totalArticlesNoDuplicates / numberThreads, totalArticlesNoDuplicates);

                for (int i = start10; i < end10; i++) {
                    Article art = allArticles.get(i);
                    if (!art.language.equals("english")) continue;
                    String uuid = art.uuid;

                    String text = art.text.toLowerCase();
                    String[] tokens = text.split("\\s+");

                    Set<String> uniqueWordsInThisArticle = new HashSet<>();

                    for (String tok : tokens) {
                        tok = tok.replaceAll("[^a-zA-Z]", "");

                        if (tok.isEmpty()) continue;
                        if (linkingWordsList.contains(tok)) continue;

                        uniqueWordsInThisArticle.add(tok);
                    }

                    for (String w : uniqueWordsInThisArticle) {
                        wordToArticles
                                .computeIfAbsent(w, k -> ConcurrentHashMap.newKeySet())
                                .add(uuid);
                    }
                }

                try {
                    barrier.await();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            threads[t].start();
        }

        for (int i = 0; i < numberThreads; i++) {
            try {
                threads[i].join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        List<Map.Entry<String, Set<String>>> wordsList = new ArrayList<>(wordToArticles.entrySet());
        wordsList.sort((a, b) -> {
            int cmp = Integer.compare(b.getValue().size(), a.getValue().size());
            if (cmp != 0) return cmp;
            return a.getKey().compareTo(b.getKey());
        });

        try (BufferedWriter bw = new BufferedWriter(new FileWriter("keywords_count.txt"))) {
            for (var e : wordsList) {
                bw.write(e.getKey() + " " + e.getValue().size());
                bw.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        //Scrierea fisierului "all_articles.txt"
        try (BufferedWriter bw = new BufferedWriter(new FileWriter("all_articles.txt"))) {
            for (Article article : allArticles) {
                bw.write(article.uuid + " " + article.published);
                bw.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Scrierea fisierului "reports.txt"
        try (BufferedWriter bw = new BufferedWriter(new FileWriter("reports.txt"))) {

            // 1. duplicates_found
            bw.write("duplicates_found - " + duplicates.size());
            bw.newLine();

            // 2. unique_articles
            bw.write("unique_articles - " + allArticles.size());
            bw.newLine();

            //3. best_author - <nume_autor> <count>
            Map<String, Integer> authorCount = new HashMap<>();
            for (Article a : allArticles)
                authorCount.merge(a.author, 1, Integer::sum);

            var bestAuthor = authorCount.entrySet().stream()
                    .sorted((a, b) -> {
                        int cmp = b.getValue().compareTo(a.getValue());
                        return (cmp != 0) ? cmp : a.getKey().compareTo(b.getKey());
                    })
                    .findFirst().orElse(null);

            if (bestAuthor != null)
                bw.write("best_author - " + bestAuthor.getKey() + " " + bestAuthor.getValue());
            else
                bw.write("best_author - NONE 0");
            bw.newLine();

            // 4. top_language - <limba> <count>
            var topLanguage = languageMap.entrySet().stream()
                    .sorted((a, b) -> {
                        int cmp = Integer.compare(b.getValue().size(), a.getValue().size());
                        return (cmp != 0) ? cmp : a.getKey().compareTo(b.getKey());
                    })
                    .findFirst().orElse(null);

            if (topLanguage != null)
                bw.write("top_language - " + topLanguage.getKey() + " " + topLanguage.getValue().size());
            else
                bw.write("top_language - NONE 0");
            bw.newLine();

            // 5. top_category - <categorie_normalizata> <count>
            var topCategory = categoryMap.entrySet().stream()
                    .sorted((a, b) -> {
                        int cmp = Integer.compare(b.getValue().size(), a.getValue().size());
                        return (cmp != 0) ? cmp : a.getKey().compareTo(b.getKey());
                    })
                    .findFirst().orElse(null);

            if (topCategory != null)
                bw.write("top_category - " +
                        normalizeCategoryName(topCategory.getKey()) + " " +
                        topCategory.getValue().size());
            else
                bw.write("top_category - NONE 0");
            bw.newLine();

            // 6. most_recent_article - <published> <url>
            Article mostRecent = allArticles.stream()
                    .max((a, b) -> {
                        int cmp = a.published.compareTo(b.published);
                        if (cmp != 0) return cmp;
                        return b.uuid.compareTo(a.uuid);
                    })
                    .orElse(null);

            if (mostRecent != null)
                bw.write("most_recent_article - " +
                        mostRecent.published + " " + mostRecent.url);
            else
                bw.write("most_recent_article - NONE NONE");
            bw.newLine();

            // 7. top_keyword_en - <cuvant> <count>
            var topKeyword = wordToArticles.entrySet().stream()
                    .sorted((a, b) -> {
                        int cmp = Integer.compare(b.getValue().size(), a.getValue().size());
                        return (cmp != 0) ? cmp : a.getKey().compareTo(b.getKey());
                    })
                    .findFirst().orElse(null);

            if (topKeyword != null)
                bw.write("top_keyword_en - " +
                        topKeyword.getKey() + " " + topKeyword.getValue().size());
            else
                bw.write("top_keyword_en - NONE 0");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Functii auxiliare
    private static String normalizeCategoryName(String category) {
        return category.replace(",", "").replaceAll("\\s+", "_");
    }

    private static <T> void mergeList(List<T> list, int left, int mid, int right, Comparator<T> comparator) {
        List<T> temp = new ArrayList<>(list.subList(left, right + 1));
        int i = 0, j = mid - left + 1, k = left;
        int leftSize = mid - left + 1;

        while (i < leftSize && j < temp.size()) {
            if (comparator.compare(temp.get(i), temp.get(j)) <= 0) {
                list.set(k++, temp.get(i++));
            } else {
                list.set(k++, temp.get(j++));
            }
        }

        while (i < leftSize) list.set(k++, temp.get(i++));
        while (j < temp.size()) list.set(k++, temp.get(j++));
    }
}