package charmy;

import javax.swing.DefaultListModel;
import java.io.FileWriter;
import java.io.PrintWriter;

public class HistoryManager {

    private DefaultListModel<String> model =
            new DefaultListModel<>();

    public DefaultListModel<String> getModel() {

        return model;
    }

    public void add(String text) {

        model.addElement(text);

        saveToFile(text);
    }

    public void clear() {

        model.clear();
    }

    // Save history to file
    private void saveToFile(String text) {

        try {

            PrintWriter writer =
                    new PrintWriter(
                            new FileWriter(
                                    "history.txt",
                                    true
                            )
                    );

            writer.println(text);

            writer.close();

        } catch (Exception ex) {

            ex.printStackTrace();
        }
    }
}