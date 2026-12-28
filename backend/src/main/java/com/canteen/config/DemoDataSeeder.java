package com.canteen.config;

import com.canteen.auth.User;
import com.canteen.auth.UserRepository;
import com.canteen.auth.UserRole;
import com.canteen.catalog.Category;
import com.canteen.catalog.CategoryRepository;
import com.canteen.catalog.Product;
import com.canteen.card.CanteenCard;
import com.canteen.card.CanteenCardRepository;
import com.canteen.catalog.ProductRepository;
import com.canteen.common.HashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
@Profile("demo")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CanteenCardRepository cardRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public DemoDataSeeder(
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            CanteenCardRepository cardRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.cardRepository = cardRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        seedSettings();
        seedPurchaseLimits();
        seedUsers();
        seedCards();
        seedCatalog();
        log.info("[DEMO] Stage 3 demo data verified (users, cards, 5 categories, 30 products) (users, 5 categories, 30 products).");
    }

    private void seedSettings() {
        insertSetting("stock_hold_minutes", "10", "Minutes stock is held during payment");
        insertSetting("collection_expiry_days", "1", "Working days after Ready before uncollected order expires");
        insertSetting("card_approval_minutes", "5", "Minutes a single-use card scan approval remains valid");
    }

    private void insertSetting(String key, String value, String desc) {
        jdbcTemplate.update(
                "INSERT IGNORE INTO app_settings (setting_key, setting_value, description) VALUES (?, ?, ?)",
                key, value, desc
        );
    }

    private void seedPurchaseLimits() {
        insertLimit("CONSTABLE", "6000.00");
        insertLimit("HEAD_CONSTABLE", "8000.00");
        insertLimit("INSPECTOR", "12000.00");
        insertLimit("STAFF", "0.00");
    }

    private void insertLimit(String rank, String amount) {
        jdbcTemplate.update(
                "INSERT IGNORE INTO purchase_limits (rank_category, monthly_amount) VALUES (?, ?)",
                rank, amount
        );
    }

    private void seedUsers() {
        createUserIfMissing("STAFF001", "Canteen Supervisor (Demo)", "9000000001", "Staff@123",
                UserRole.STAFF, "STAFF", true);
        createUserIfMissing("POL1001", "Arun Kumar (Demo)", "9000000101", "Demo@1234",
                UserRole.USER, "CONSTABLE", true);
        createUserIfMissing("POL1002", "Meena Devi (Demo)", "9000000102", "Demo@1234",
                UserRole.USER, "HEAD_CONSTABLE", true);
        createUserIfMissing("POL1003", "Senthil Nathan (Demo)", "9000000103", "Demo@1234",
                UserRole.USER, "INSPECTOR", true);
        createUserIfMissing("POL1004", "Priya Shankar (Demo)", "9000000104", null,
                UserRole.USER, "CONSTABLE", false);
    }

    private void createUserIfMissing(
            String govtIdCode, String name, String mobile, String rawPassword,
            UserRole role, String rankCategory, boolean registered
    ) {
        if (userRepository.existsByGovtIdCodeIgnoreCase(govtIdCode)) {
            return;
        }
        User user = new User();
        user.setGovtIdCode(govtIdCode);
        user.setName(name);
        user.setMobile(mobile);
        user.setRole(role);
        user.setRankCategory(rankCategory);
        user.setActive(true);
        user.setRegistered(registered);
        if (rawPassword != null) {
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
        }
        userRepository.save(user);
    }


    private void seedCards() {
        seedCardFor("POL1001", "TNP-DEMO-CARD-1001");
        seedCardFor("POL1002", "TNP-DEMO-CARD-1002");
        seedCardFor("POL1003", "TNP-DEMO-CARD-1003");
        seedCardFor("POL1004", "TNP-DEMO-CARD-1004");
    }

    private void seedCardFor(String govtIdCode, String rawToken) {
        userRepository.findByGovtIdCodeIgnoreCase(govtIdCode).ifPresent(user -> {
            if (cardRepository.existsByUserId(user.getId())) {
                return;
            }
            CanteenCard card = new CanteenCard();
            card.setUserId(user.getId());
            card.setCardTokenHash(HashUtil.sha256Hex(rawToken));
            card.setValidUntil(LocalDate.now().plusYears(2));
            card.setActive(true);
            cardRepository.save(card);
        });
    }

    private void seedCatalog() {
        Category groceries = getOrCreateCategory("Groceries", "மளிகை பொருட்கள்", 1);
        Category oils = getOrCreateCategory("Oils & Spices", "எண்ணெய் மற்றும் மசாலா", 2);
        Category beverages = getOrCreateCategory("Beverages & Snacks", "பானங்கள் மற்றும் சிற்றுண்டி", 3);
        Category personal = getOrCreateCategory("Personal Care", "தனிநபர் பராமரிப்பு", 4);
        Category household = getOrCreateCategory("Household", "வீட்டு உபயோகப் பொருட்கள்", 5);

        List<SeedProduct> items = List.of(
                // Groceries (6)
                new SeedProduct(groceries, "Ponni Rice (5 kg)", "பொன்னி அரிசி (5 கிலோ)", "285.00", "ponni-rice", 40),
                new SeedProduct(groceries, "Toor Dal (1 kg)", "துவரம் பருப்பு (1 கிலோ)", "148.00", "toor-dal", 35),
                new SeedProduct(groceries, "Urad Dal (1 kg)", "உளுத்தம் பருப்பு (1 கிலோ)", "132.00", "urad-dal", 30),
                new SeedProduct(groceries, "Whole Wheat Atta (5 kg)", "கோதுமை மாவு (5 கிலோ)", "220.00", "wheat-flour", 25),
                new SeedProduct(groceries, "Refined Sugar (1 kg)", "சர்க்கரை (1 கிலோ)", "44.00", "white-sugar", 50),
                new SeedProduct(groceries, "Iodised Salt (1 kg)", "அயோடின் உப்பு (1 கிலோ)", "22.00", "crystal-salt", 60),
                // Oils & Spices (6)
                new SeedProduct(oils, "Sunflower Oil (1 L)", "சூரியகாந்தி எண்ணெய் (1 லிட்டர்)", "138.00", "sunflower-oil", 32),
                new SeedProduct(oils, "Gingelly Oil (500 ml)", "நல்லெண்ணெய் (500 மி.லி)", "195.00", "gingelly-oil", 24),
                new SeedProduct(oils, "Pure Coconut Oil (500 ml)", "தேங்காய் எண்ணெய் (500 மி.லி)", "118.00", "coconut-oil", 28),
                new SeedProduct(oils, "Turmeric Powder (200 g)", "மஞ்சள் தூள் (200 கிராம்)", "54.00", "turmeric-powder", 40),
                new SeedProduct(oils, "Red Chilli Powder (200 g)", "மிளகாய் தூள் (200 கிராம்)", "68.00", "chilli-powder", 36),
                new SeedProduct(oils, "Sambar Masala (200 g)", "சாம்பார் மசாலா (200 கிராம்)", "62.00", "sambar-powder", 30),
                // Beverages & Snacks (6)
                new SeedProduct(beverages, "Filter Coffee (200 g)", "பில்டர் காபி (200 கிராம்)", "145.00", "filter-coffee", 22),
                new SeedProduct(beverages, "Assam Leaf Tea (250 g)", "தேயிலை தூள் (250 கிராம்)", "115.00", "leaf-tea", 30),
                new SeedProduct(beverages, "Malt Health Drink (500 g)", "ஊட்டச்சத்து பானம் (500 கிராம்)", "235.00", "health-drink", 18),
                new SeedProduct(beverages, "Milk Powder (400 g)", "பால் பவுடர் (400 கிராம்)", "210.00", "milk-powder", 20),
                new SeedProduct(beverages, "Marie Biscuits (250 g)", "மேரி பிஸ்கட் (250 கிராம்)", "34.00", "marie-biscuits", 45),
                new SeedProduct(beverages, "Glucose Biscuits (200 g)", "குளுக்கோஸ் பிஸ்கட் (200 கிராம்)", "26.00", "glucose-biscuits", 55),
                // Personal Care (6)
                new SeedProduct(personal, "Bath Soap Pack (4 x 100 g)", "குளியல் சோப் (4 x 100 கிராம்)", "118.00", "bath-soap", 40),
                new SeedProduct(personal, "Herbal Toothpaste (150 g)", "மூலிகை பற்பசை (150 கிராம்)", "82.00", "toothpaste", 38),
                new SeedProduct(personal, "Soft Toothbrush (Pack of 2)", "பல் துலக்கி (2 எண்ணிக்கை)", "46.00", "toothbrush", 42),
                new SeedProduct(personal, "Mild Shampoo (180 ml)", "ஷாம்பூ (180 மி.லி)", "128.00", "shampoo", 26),
                new SeedProduct(personal, "Light Hair Oil (200 ml)", "தலை எண்ணெய் (200 மி.லி)", "92.00", "hair-oil", 28),
                new SeedProduct(personal, "Liquid Hand Wash (250 ml)", "கை கழுவும் திரவம் (250 மி.லி)", "89.00", "hand-wash", 30),
                // Household (6)
                new SeedProduct(household, "Detergent Powder (1 kg)", "சலவைத் தூள் (1 கிலோ)", "98.00", "detergent-powder", 35),
                new SeedProduct(household, "Washing Bar (Pack of 4)", "சலவை சோப் (4 எண்ணிக்கை)", "58.00", "detergent-bar", 44),
                new SeedProduct(household, "Dishwash Gel (250 ml)", "பாத்திர திரவம் (250 மி.லி)", "64.00", "dishwash-gel", 32),
                new SeedProduct(household, "Floor Cleaner (500 ml)", "தரை சுத்திகரிப்பான் (500 மி.லி)", "88.00", "floor-cleaner", 25),
                new SeedProduct(household, "Steel Scrubber (Pack of 3)", "பாத்திர கம்பி (3 எண்ணிக்கை)", "42.00", "steel-scrubber", 40),
                new SeedProduct(household, "Safety Matches (Pack of 10)", "தீப்பெட்டி (10 எண்ணிக்கை)", "20.00", "match-box", 60)
        );

        for (SeedProduct sp : items) {
            if (productRepository.existsByNameEnIgnoreCase(sp.nameEn())) {
                continue;
            }
            Product p = new Product();
            p.setCategory(sp.category());
            p.setNameEn(sp.nameEn());
            p.setNameTa(sp.nameTa());
            p.setPrice(new BigDecimal(sp.price()));
            p.setImageUrl("/images/products/" + sp.slug() + ".png");
            p.setStockQty(sp.stockQty());
            p.setAvailable(true);
            productRepository.save(p);
        }
    }

    private Category getOrCreateCategory(String nameEn, String nameTa, int sortOrder) {
        return categoryRepository.findByNameEnIgnoreCase(nameEn).orElseGet(() -> {
            Category c = new Category();
            c.setNameEn(nameEn);
            c.setNameTa(nameTa);
            c.setSortOrder(sortOrder);
            c.setActive(true);
            return categoryRepository.save(c);
        });
    }

    private record SeedProduct(Category category, String nameEn, String nameTa, String price, String slug, int stockQty) {}
}
