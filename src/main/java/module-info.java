module com.lab8_2 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;

    opens com.p2p to javafx.fxml;
    opens com.p2p.ui to javafx.fxml;
    opens com.p2p.model to javafx.base;

    exports com.p2p;
    exports com.p2p.ui;
    exports com.p2p.model;
    exports com.p2p.audio;
    exports com.p2p.network;
}