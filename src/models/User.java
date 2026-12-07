package models;

public abstract class User {
    protected final String name;
    public User(String name) { this.name = name; }
    public String getName() { return name; }
    public abstract String getRole();

    public static class AppConfigSingleton {
        private static AppConfigSingleton instance;
        public final String currency = "₹";
        private AppConfigSingleton() {}
        public static synchronized AppConfigSingleton getInstance() {
            if (instance == null) instance = new AppConfigSingleton();
            return instance;
        }
    }

    public static class Customer extends User {
        public Customer(String name) { super(name); }
        public String getRole() { return "Customer"; }
    }

    public static class Admin extends User {
        public Admin(String name) { super(name); }
        public String getRole() { return "Admin"; }
    }

    public static class UserFactory {
        public static User createUser(String role, String name) {
            if ("admin".equalsIgnoreCase(role)) return new Admin(name);
            return new Customer(name);
        }
    }
}

