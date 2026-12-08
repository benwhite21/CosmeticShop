package org.example.cosmeticshop.service;

import org.example.cosmeticshop.dto.ChatResponse;
import org.example.cosmeticshop.dto.RecommendedProductDTO;
import org.example.cosmeticshop.entity.Product;
import org.example.cosmeticshop.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AiConsultationService {

    private static final Set<String> STOP_WORDS = Set.of(
            "tư", "vấn", "giúp", "mình", "cho", "với", "của", "các", "những", "sản", "phẩm",
            "tìm", "mua", "cần", "muốn", "có", "nào", "không", "được", "nhé", "ạ", "và",
            "hay", "hoặc", "là", "bị", "về", "loại", "da", "giá", "bao", "nhiêu", "shop"
    );

    private final ProductRepository productRepository;
    private final RestClient restClient;

    @Value("${gemini.api.key}")
    private String apiKey;

    private List<String> cachedValidModels = new ArrayList<>();
    private String lastWorkingModel = null;
    private String cachedCatalog = "";
    private long lastCacheTime = 0;
    private static final long CACHE_TTL_MS = 5 * 60 * 1000;

    public AiConsultationService(ProductRepository productRepository) {
        this.productRepository = productRepository;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @SuppressWarnings("rawtypes")
    private List<String> getAvailableModels() {
        if (!cachedValidModels.isEmpty()) {
            return cachedValidModels;
        }
        try {
            Map res = restClient.get()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models?key=" + apiKey.trim())
                    .retrieve()
                    .body(Map.class);

            if (res != null && res.containsKey("models")) {
                List models = (List) res.get("models");
                List<String> flashModels = new ArrayList<>();
                List<String> otherModels = new ArrayList<>();

                for (Object item : models) {
                    Map m = (Map) item;
                    String name = String.valueOf(m.get("name")).replace("models/", "");
                    List methods = (List) m.get("supportedGenerationMethods");

                    if (name.contains("image") || name.contains("tts") || name.contains("audio") || name.contains("embedding")) {
                        continue;
                    }

                    if (methods != null && methods.contains("generateContent")) {
                        if (name.contains("flash")) {
                            flashModels.add(name);
                        } else if (name.contains("gemma") || name.contains("pro")) {
                            otherModels.add(name);
                        }
                    }
                }
                cachedValidModels.addAll(flashModels);
                cachedValidModels.addAll(otherModels);
            }
        } catch (Exception e) {
            System.out.println("Không lấy được danh sách model: " + e.getMessage());
        }

        if (cachedValidModels.isEmpty()) {
            cachedValidModels = List.of("gemini-3.8-flash", "gemma-3-27b-it");
        }
        return cachedValidModels;
    }

    private String getProductCatalog() {
        long now = System.currentTimeMillis();
        if (!cachedCatalog.isEmpty() && (now - lastCacheTime) < CACHE_TTL_MS) {
            return cachedCatalog;
        }
        List<Product> products = productRepository.findAll();
        cachedCatalog = products.stream()
                .map(p -> {
                    String desc = p.getDescription() != null ? p.getDescription() : "";
                    if (desc.length() > 120) {
                        desc = desc.substring(0, 120) + "...";
                    }
                    String brand = p.getBrand() != null ? p.getBrand().getName() : "Chính hãng";
                    String cat = p.getCategory() != null ? p.getCategory().getName() : "Mỹ phẩm";
                    return String.format("- [ID:%d] %s | Giá: %s VNĐ | Thương hiệu: %s | Danh mục: %s | Kho: %s | %s",
                            p.getId(), p.getName(), p.getPrice(), brand, cat, p.getStock(), desc);
                })
                .collect(Collectors.joining("\n"));
        lastCacheTime = now;
        return cachedCatalog;
    }

    public String consultCustomer(String userMessage, String skinType) {
        return consultCustomerWithProducts(userMessage, skinType).reply();
    }

    @SuppressWarnings("rawtypes")
    public ChatResponse consultCustomerWithProducts(String userMessage, String skinType) {
        List<Product> allProducts = productRepository.findAll();
        try {
            String productCatalog = getProductCatalog();
            String prompt = """
                    Bạn là chuyên viên tư vấn của CosmeticShop. Trả lời ngắn gọn (tối đa 3-4 câu), thân thiện, gợi ý đúng tên sản phẩm có trong danh sách sau:
                    %s
                    
                    Khách hàng (Loại da: %s): %s
                    """.formatted(
                    productCatalog.isEmpty() ? "Chưa có dữ liệu sản phẩm." : productCatalog,
                    (skinType != null && !skinType.isBlank()) ? skinType : "Chưa rõ",
                    userMessage
            );

            if (apiKey != null && !apiKey.isBlank() && !"INVALID_TEST_KEY".equals(apiKey.trim())) {
                long deadlineMs = System.currentTimeMillis() + 9000L;
                List<String> modelsToTry = new ArrayList<>(getAvailableModels());
                if (lastWorkingModel != null && modelsToTry.remove(lastWorkingModel)) {
                    modelsToTry.add(0, lastWorkingModel);
                }

                int tried = 0;
                for (String model : modelsToTry) {
                    if (tried >= 3 || System.currentTimeMillis() > deadlineMs) {
                        break;
                    }
                    tried++;
                    try {
                        Map<String, Object> generationConfig = new HashMap<>();
                        generationConfig.put("maxOutputTokens", 400);
                        generationConfig.put("temperature", 0.7);
                        if (model.startsWith("gemini-3") || model.startsWith("gemini-2.5")) {
                            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", 0));
                        }

                        Map<String, Object> requestBody = new HashMap<>();
                        requestBody.put("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
                        if (!model.startsWith("gemma")) {
                            requestBody.put("generationConfig", generationConfig);
                        }

                        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                                + model + ":generateContent?key=" + apiKey.trim();

                        Map response = restClient.post()
                                .uri(endpoint)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(requestBody)
                                .retrieve()
                                .body(Map.class);

                        if (response != null && response.containsKey("candidates")) {
                            List candidates = (List) response.get("candidates");
                            Map firstCandidate = (Map) candidates.get(0);
                            Map content = (Map) firstCandidate.get("content");
                            List parts = (List) content.get("parts");
                            Map firstPart = (Map) parts.get(0);

                            lastWorkingModel = model;
                            String replyText = String.valueOf(firstPart.get("text"));
                            List<RecommendedProductDTO> recommended = resolveRecommendedProducts(allProducts, replyText, userMessage, skinType);
                            return new ChatResponse(replyText, recommended);
                        }
                    } catch (RestClientResponseException e) {
                        System.out.println("Model " + model + " lỗi (" + e.getStatusCode().value() + "), thử model kế tiếp...");
                    } catch (Exception e) {
                        System.out.println("Model " + model + " timeout/lỗi kết nối, chuyển model kế tiếp...");
                    }
                }
            }

            return fallbackLocalRecommendation(allProducts, userMessage, skinType);

        } catch (Exception e) {
            e.printStackTrace();
            return new ChatResponse("Lỗi hệ thống: " + e.getMessage(), List.of());
        }
    }

    private ChatResponse fallbackLocalRecommendation(List<Product> allProducts, String userMessage, String skinType) {
        List<Product> matched = findMatchingProducts(allProducts, userMessage, skinType);

        if (!matched.isEmpty()) {
            String items = matched.stream()
                    .map(p -> p.getName() + " (" + p.getPrice() + " VNĐ)")
                    .collect(Collectors.joining(", "));
            String reply = "Chào bạn, với tình trạng " + (skinType != null && !skinType.isBlank() ? skinType : "da của bạn")
                    + ", CosmeticShop gợi ý bạn tham khảo các sản phẩm hiện có: " + items + ".";
            return new ChatResponse(reply, toDtos(matched));
        }

        if (!allProducts.isEmpty() && isGeneralProductInquiry(userMessage)) {
            List<Product> top = allProducts.stream().limit(3).toList();
            String items = top.stream()
                    .map(p -> p.getName() + " (" + p.getPrice() + " VNĐ)")
                    .collect(Collectors.joining(", "));
            String reply = "Chào bạn! Dưới đây là một số sản phẩm nổi bật tại CosmeticShop mà bạn có thể tham khảo: " + items + ".";
            return new ChatResponse(reply, toDtos(top));
        }

        return new ChatResponse(
                "Hiện máy chủ AI đang quá tải tạm thời. Bạn có thể tham khảo các sản phẩm nổi bật ngay tại trang chủ CosmeticShop hoặc thử nhắn lại sau vài giây nhé!",
                List.of()
        );
    }

    private List<RecommendedProductDTO> resolveRecommendedProducts(List<Product> allProducts,
                                                                     String replyText,
                                                                     String userMessage,
                                                                     String skinType) {
        if (allProducts == null || allProducts.isEmpty()) {
            return List.of();
        }
        String normReply = normalize(replyText);
        Set<Product> matchedInReply = new LinkedHashSet<>();

        for (Product p : allProducts) {
            if (p.getName() == null) continue;
            String normName = normalize(p.getName());
            if (!normName.isEmpty() && normReply.contains(normName)) {
                matchedInReply.add(p);
            } else if (p.getId() != null && replyText != null && replyText.contains("[ID:" + p.getId() + "]")) {
                matchedInReply.add(p);
            }
        }

        if (!matchedInReply.isEmpty()) {
            return toDtos(matchedInReply.stream().limit(4).toList());
        }

        List<Product> keywordMatches = findMatchingProducts(allProducts, userMessage, skinType);
        if (!keywordMatches.isEmpty()) {
            return toDtos(keywordMatches);
        }

        if (isGeneralProductInquiry(userMessage)) {
            return toDtos(allProducts.stream().limit(3).toList());
        }
        return List.of();
    }

    private List<Product> findMatchingProducts(List<Product> allProducts, String userMessage, String skinType) {
        if (allProducts == null || allProducts.isEmpty()) {
            return List.of();
        }
        String normQuery = normalize(userMessage);
        String normSkin = normalize(skinType);
        List<String> tokens = extractTokens(normQuery);

        record ScoredProduct(Product product, int score) {}

        return allProducts.stream()
                .map(p -> {
                    int score = 0;
                    String normName = normalize(p.getName());
                    String normDesc = normalize(p.getDescription());
                    String normCat = p.getCategory() != null ? normalize(p.getCategory().getName()) : "";
                    String normBrand = p.getBrand() != null ? normalize(p.getBrand().getName()) : "";
                    String combined = normName + " " + normDesc + " " + normCat + " " + normBrand;

                    if (!normName.isEmpty() && normQuery.contains(normName)) {
                        score += 10;
                    }
                    if (!normQuery.isEmpty() && normQuery.length() >= 2 && normDesc.contains(normQuery)) {
                        score += 5;
                    }
                    for (String token : tokens) {
                        if (normName.contains(token)) {
                            score += 4;
                        } else if (normCat.contains(token) || normBrand.contains(token)) {
                            score += 3;
                        } else if (normDesc.contains(token)) {
                            score += 2;
                        }
                    }
                    if (!normSkin.isEmpty() && combined.contains(normSkin)) {
                        score += 2;
                    }
                    return new ScoredProduct(p, score);
                })
                .filter(sp -> sp.score() > 0)
                .sorted(Comparator.comparingInt(ScoredProduct::score).reversed())
                .limit(4)
                .map(ScoredProduct::product)
                .toList();
    }

    private boolean isGeneralProductInquiry(String message) {
        String norm = normalize(message);
        return norm.contains("san pham") || norm.contains("goi y") || norm.contains("tu van")
                || norm.contains("ban chay") || norm.contains("my pham") || norm.contains("cham soc da");
    }

    private List<String> extractTokens(String normalizedText) {
        if (normalizedText.isEmpty()) {
            return List.of();
        }
        String[] raw = normalizedText.split("\\s+");
        List<String> tokens = new ArrayList<>();
        for (String w : raw) {
            if (w.length() >= 2 && !STOP_WORDS.contains(w)) {
                tokens.add(w);
            }
        }
        return tokens;
    }

    private String normalize(String input) {
        if (input == null) return "";
        String decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return decomposed;
    }

    private List<RecommendedProductDTO> toDtos(List<Product> products) {
        return products.stream()
                .map(p -> {
                    String desc = p.getDescription() != null ? p.getDescription().trim() : "Sản phẩm chính hãng CosmeticShop.";
                    if (desc.length() > 90) {
                        desc = desc.substring(0, 90) + "...";
                    }
                    return new RecommendedProductDTO(
                            p.getId(),
                            p.getName(),
                            p.getPrice(),
                            p.getStock() != null ? p.getStock() : 0,
                            p.getImageUrl(),
                            p.getBrand() != null ? p.getBrand().getName() : "Chính hãng",
                            p.getCategory() != null ? p.getCategory().getName() : "Mỹ phẩm",
                            desc
                    );
                })
                .toList();
    }
}