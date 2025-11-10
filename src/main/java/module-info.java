module org.example.demo1 {
    // --- JavaFX modules ---
    requires javafx.controls;
    requires javafx.fxml;

    // --- Hibernate + JPA ---
    requires org.hibernate.orm.core;
    requires jakarta.persistence;

    // --- JDBC + Naming (critical for this fix) ---
    requires java.sql;
    requires java.naming; // ✅ THIS fixes javax.naming.Referenceable

    // --- Optional (for angus-activation if Hibernate needs it) ---
    requires org.eclipse.angus.activation;
    requires com.google.gson;
    requires okhttp3;
    requires java.desktop;
    requires jdk.httpserver; // ✅ For Desktop.browse()
    // --- Package visibility ---
    opens org.example.demo1 to javafx.fxml;
    opens org.example.demo1.model to org.hibernate.orm.core;
    exports org.example.demo1;
}
