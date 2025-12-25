import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;

public class Main {
    private JTextField searchField;
    private JButton searchBtn;
    private JButton downloadBtn;
    private JButton playBtn;
    private JLabel statusLabel;
    private JList<String> resultsList;
    private DefaultListModel<String> listModel;
    private JProgressBar progressBar;

    private String currentUrl = null;
    private String currentSong = null;

    private JFrame frame;

    public Main() {
        frame = new JFrame("Music Downloader");
        setupUI();
        setupListeners();
        frame.setVisible(true);
    }

    private void setupUI() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());

        // Панель поиска
        JPanel searchPanel = new JPanel();
        searchField = new JTextField(25);
        searchBtn = new JButton("Найти");

        searchPanel.add(new JLabel("Песня:"));
        searchPanel.add(searchField);
        searchPanel.add(searchBtn);

        // Список результатов
        listModel = new DefaultListModel<>();
        resultsList = new JList<>(listModel);
        JScrollPane scrollPane = new JScrollPane(resultsList);

        // Панель управления
        JPanel controlPanel = new JPanel();
        downloadBtn = new JButton("Скачать");
        playBtn = new JButton("Слушать");
        downloadBtn.setEnabled(false);
        playBtn.setEnabled(false);

        controlPanel.add(downloadBtn);
        controlPanel.add(playBtn);

        // Панель статуса
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel("Готов");
        progressBar = new JProgressBar();
        progressBar.setVisible(false);

        statusPanel.add(statusLabel, BorderLayout.CENTER);
        statusPanel.add(progressBar, BorderLayout.SOUTH);

        // Добавляем все компоненты
        frame.add(searchPanel, BorderLayout.NORTH);
        frame.add(scrollPane, BorderLayout.CENTER);
        frame.add(controlPanel, BorderLayout.SOUTH);
        frame.add(statusPanel, BorderLayout.PAGE_END);

        frame.setSize(600, 400);
        frame.setLocationRelativeTo(null);
    }

    private void setupListeners() {
        searchBtn.addActionListener(e -> searchMusic());
        searchField.addActionListener(e -> searchMusic());

        downloadBtn.addActionListener(e -> downloadMusic());
        playBtn.addActionListener(e -> playMusic());

        resultsList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int idx = resultsList.getSelectedIndex();
                if (idx >= 0) {
                    currentSong = listModel.getElementAt(idx);
                    statusLabel.setText("Выбрано: " + currentSong);
                    downloadBtn.setEnabled(true);
                    playBtn.setEnabled(true);
                }
            }
        });
    }

    private void searchMusic() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            statusLabel.setText("Введите запрос");
            return;
        }

        statusLabel.setText("Ищем...");
        searchBtn.setEnabled(false);
        progressBar.setVisible(true);
        progressBar.setIndeterminate(true);

        new Thread(() -> {
            try {
                String url = "https://mp3party.net/search?q=" + query.replace(" ", "+");
                Document doc = Jsoup.connect(url).timeout(10000).get();

                Elements songs = doc.select(".play-btn");

                SwingUtilities.invokeLater(() -> {
                    listModel.clear();

                    for (Element song : songs) {
                        String name = song.attr("data-name");
                        String link = song.attr("data-url");

                        if (!name.isEmpty()) {
                            listModel.addElement(name);

                            if (currentSong == null) {
                                currentSong = name;
                                currentUrl = link;
                            }
                        }
                    }

                    progressBar.setVisible(false);
                    searchBtn.setEnabled(true);

                    if (listModel.getSize() > 0) {
                        statusLabel.setText("Найдено: " + listModel.getSize());
                    } else {
                        statusLabel.setText("Не найдено");
                    }
                });

            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    progressBar.setVisible(false);
                    searchBtn.setEnabled(true);
                    statusLabel.setText("Ошибка: " + e.getMessage());
                });
                e.printStackTrace();
            }
        }).start();
    }

    private void downloadMusic() {
        if (currentSong == null) {
            JOptionPane.showMessageDialog(frame, "Выберите песню",
                    "Ошибка", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

        if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            File dir = chooser.getSelectedFile();
            String filename = currentSong.replaceAll("[\\\\/:*?\"<>|]", "_") + ".mp3";
            File output = new File(dir, filename);

            new Thread(() -> downloadFile(output)).start();
        }
    }

    private void downloadFile(File output) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Скачиваем...");
            progressBar.setVisible(true);
            progressBar.setValue(0);
            downloadBtn.setEnabled(false);
        });

        try {
            if (currentUrl != null) {
                String audioUrl = getAudioUrl(currentUrl);

                if (audioUrl != null) {
                    URL url = new URI(audioUrl).toURL();
                    URLConnection conn = url.openConnection();
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0");

                    try (BufferedInputStream in = new BufferedInputStream(conn.getInputStream());
                         FileOutputStream out = new FileOutputStream(output)) {

                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        long total = 0;
                        long size = conn.getContentLengthLong();

                        while ((bytesRead = in.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                            total += bytesRead;

                            if (size > 0) {
                                int percent = (int)((total * 100) / size);
                                SwingUtilities.invokeLater(() -> {
                                    progressBar.setValue(percent);
                                    statusLabel.setText("Скачано: " + percent + "%");
                                });
                            }
                        }
                    }

                    SwingUtilities.invokeLater(() -> {
                        progressBar.setVisible(false);
                        downloadBtn.setEnabled(true);
                        statusLabel.setText("Готово!");
                        JOptionPane.showMessageDialog(frame, "Песня скачана",
                                "Успех", JOptionPane.INFORMATION_MESSAGE);
                    });
                }
            }

        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> {
                progressBar.setVisible(false);
                downloadBtn.setEnabled(true);
                statusLabel.setText("Ошибка скачивания");
            });
            e.printStackTrace();
        }
    }

    private String getAudioUrl(String pageUrl) {
        try {
            Document doc = Jsoup.connect(pageUrl).timeout(8000).get();
            Element audio = doc.select("source[type=audio/mpeg]").first();

            if (audio != null) {
                return audio.absUrl("src");
            }

            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void playMusic() {
        if (currentSong == null) return;

        try {
            String query = currentSong.replace(" ", "+");
            Desktop.getDesktop().browse(
                    new URI("https://www.youtube.com/results?search_query=" + query)
            );
            statusLabel.setText("Открываем в браузере...");
        } catch (Exception e) {
            statusLabel.setText("Ошибка открытия");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                // Игнорируем
            }

            new Main();
        });
    }
}