module com.lab8_2 {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.lab8_2 to javafx.fxml;
    exports com.lab8_2;
}