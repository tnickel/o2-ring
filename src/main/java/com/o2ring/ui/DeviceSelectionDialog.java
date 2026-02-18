package com.o2ring.ui;

import com.o2ring.model.DeviceInfo;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;

import java.util.List;
import java.util.Optional;

public class DeviceSelectionDialog extends Dialog<DeviceInfo> {

    public DeviceSelectionDialog(List<DeviceInfo> devices) {
        setTitle("Geraet auswaehlen");
        setHeaderText("Mehrere O2Ring-Geraete gefunden. Bitte waehlen:");

        ListView<DeviceInfo> deviceList = new ListView<>();
        deviceList.getItems().addAll(devices);
        deviceList.setPrefHeight(200);
        deviceList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(DeviceInfo item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.name() + "  |  " + item.address() + "  |  Signal: " + item.rssi() + " dBm");
                }
            }
        });

        VBox content = new VBox(10);
        content.setPadding(new Insets(10));
        content.getChildren().add(deviceList);
        getDialogPane().setContent(content);

        ButtonType connectType = new ButtonType("Verbinden", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(connectType, ButtonType.CANCEL);

        setResultConverter(button -> {
            if (button == connectType) {
                return deviceList.getSelectionModel().getSelectedItem();
            }
            return null;
        });

        if (!devices.isEmpty()) {
            deviceList.getSelectionModel().selectFirst();
        }
    }

    public static Optional<DeviceInfo> showAndSelect(List<DeviceInfo> devices) {
        DeviceSelectionDialog dialog = new DeviceSelectionDialog(devices);
        return dialog.showAndWait();
    }
}
