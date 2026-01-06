package uz.khoshimjonov.devtools.ui;

import uz.khoshimjonov.devtools.DevToolsApp;
import uz.khoshimjonov.devtools.i18n.Messages;
import uz.khoshimjonov.devtools.port.PortManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;

public class PortsPopupWindow extends JDialog {

    private final JPanel mainPanel;
    private JPanel contentPanel;
    private JScrollPane scrollPane;
    private Timer refreshTimer;
    private SwingWorker<List<PortManager.PortInfo>, Void> loadWorker;
    private final int initialX;
    private final int initialY;
    private boolean isFirstLoad = true;

    private static final int MIN_WIDTH = 320;
    private static final int MAX_WIDTH = 650;
    private static final int MAX_HEIGHT = 500;

    public PortsPopupWindow(int x, int y) {
        super((Frame) null, false);
        this.initialX = x;
        this.initialY = y;

        setUndecorated(true);
        setAlwaysOnTop(true);

        mainPanel = new JPanel(new BorderLayout(0, 0));
        mainPanel.setBackground(new Color(30, 30, 34));
        mainPanel.setBorder(BorderFactory.createLineBorder(new Color(55, 55, 60), 1));

        JPanel header = createHeader();
        mainPanel.add(header, BorderLayout.NORTH);

        showLoading();

        setContentPane(mainPanel);
        setSize(MIN_WIDTH, 150);
        positionWindow(initialX, initialY);

        loadPortsAsync();

        addWindowFocusListener(new WindowFocusListener() {
            public void windowGainedFocus(WindowEvent e) {}
            public void windowLostFocus(WindowEvent e) {
                SwingUtilities.invokeLater(() -> {
                    Window[] windows = Window.getWindows();
                    for (Window w : windows) {
                        if (w instanceof JDialog && w.isVisible() && w != PortsPopupWindow.this) {
                            return;
                        }
                    }
                    dispose();
                });
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    dispose();
                }
            }
        });

        refreshTimer = new Timer(10000, e -> loadPortsAsync());
        refreshTimer.setInitialDelay(10000);
        refreshTimer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (refreshTimer != null) refreshTimer.stop();
                if (loadWorker != null && !loadWorker.isDone()) loadWorker.cancel(true);
            }
        });
    }

    private void showLoading() {
        JPanel loadingPanel = new JPanel(new GridBagLayout());
        loadingPanel.setBackground(new Color(30, 30, 34));
        loadingPanel.setPreferredSize(new Dimension(MIN_WIDTH - 20, 80));

        JLabel loadingLabel = new JLabel(Messages.get("ports.loading"));
        loadingLabel.setForeground(new Color(130, 130, 135));
        loadingLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        loadingPanel.add(loadingLabel);

        if (scrollPane != null) {
            mainPanel.remove(scrollPane);
        }

        mainPanel.add(loadingPanel, BorderLayout.CENTER);
        mainPanel.revalidate();
        mainPanel.repaint();
    }

    private void positionWindow(int x, int y) {
        GraphicsConfiguration gc = getGraphicsConfigurationForPoint(x, y);
        Rectangle screenBounds = gc.getBounds();
        Insets screenInsets = Toolkit.getDefaultToolkit().getScreenInsets(gc);

        int screenLeft = screenBounds.x + screenInsets.left;
        int screenTop = screenBounds.y + screenInsets.top;
        int screenRight = screenBounds.x + screenBounds.width - screenInsets.right;
        int screenBottom = screenBounds.y + screenBounds.height - screenInsets.bottom;

        int windowWidth = getWidth();
        int windowHeight = getHeight();

        int newX = x;
        int newY = y;

        if (newX + windowWidth > screenRight) {
            newX = screenRight - windowWidth - 5;
        }
        if (newX < screenLeft) {
            newX = screenLeft + 5;
        }

        if (newY + windowHeight > screenBottom) {
            newY = y - windowHeight - 5;
        }
        if (newY < screenTop) {
            newY = screenTop + 5;
        }

        setLocation(newX, newY);
    }

    private GraphicsConfiguration getGraphicsConfigurationForPoint(int x, int y) {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        GraphicsDevice[] devices = ge.getScreenDevices();

        for (GraphicsDevice device : devices) {
            GraphicsConfiguration gc = device.getDefaultConfiguration();
            if (gc.getBounds().contains(x, y)) {
                return gc;
            }
        }

        return ge.getDefaultScreenDevice().getDefaultConfiguration();
    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(38, 38, 42));
        header.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JLabel titleLabel = new JLabel(Messages.get("ports.title"));
        titleLabel.setForeground(new Color(240, 240, 240));
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        header.add(titleLabel, BorderLayout.WEST);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttonPanel.setOpaque(false);

        JButton refreshBtn = createHeaderButton("R", new Color(99, 102, 241));
        refreshBtn.setToolTipText(Messages.get("menu.refresh"));
        refreshBtn.addActionListener(e -> {
            showLoading();
            loadPortsAsync();
        });
        buttonPanel.add(refreshBtn);

        JButton closeBtn = createHeaderButton("X", new Color(65, 65, 70));
        closeBtn.addActionListener(e -> dispose());
        closeBtn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { closeBtn.setBackground(new Color(200, 60, 60)); }
            public void mouseExited(MouseEvent e) { closeBtn.setBackground(new Color(65, 65, 70)); }
        });
        buttonPanel.add(closeBtn);

        header.add(buttonPanel, BorderLayout.EAST);

        return header;
    }

    private JButton createHeaderButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btn.setForeground(Color.WHITE);
        btn.setBackground(bg);
        btn.setPreferredSize(new Dimension(28, 28));
        btn.setBorder(BorderFactory.createEmptyBorder());
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void loadPortsAsync() {
        if (loadWorker != null && !loadWorker.isDone()) {
            return;
        }

        loadWorker = new SwingWorker<>() {
            @Override
            protected List<PortManager.PortInfo> doInBackground() {
                return PortManager.getActivePorts();
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    displayPorts(get());
                } catch (Exception e) {
                    displayPorts(List.of());
                }
            }
        };

        loadWorker.execute();
    }

    private void displayPorts(List<PortManager.PortInfo> ports) {
        for (Component c : mainPanel.getComponents()) {
            if (!(c instanceof JPanel && ((JPanel) c).getComponentCount() > 0 &&
                    ((JPanel) c).getComponent(0) instanceof JLabel &&
                    "Active Ports".equals(((JLabel)((JPanel) c).getComponent(0)).getText().trim())) &&
                    c != mainPanel.getComponent(0)) {
                mainPanel.remove(c);
            }
        }

        contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(new Color(30, 30, 34));
        contentPanel.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        if (ports.isEmpty()) {
            JPanel emptyPanel = new JPanel(new GridBagLayout());
            emptyPanel.setOpaque(false);
            emptyPanel.setPreferredSize(new Dimension(MIN_WIDTH - 40, 80));

            JLabel emptyLabel = new JLabel(Messages.get("ports.noports"));
            emptyLabel.setForeground(new Color(110, 110, 115));
            emptyLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));

            emptyPanel.add(emptyLabel);
            contentPanel.add(emptyPanel);
        } else {
            for (PortManager.PortInfo port : ports) {
                contentPanel.add(createPortCard(port));
                contentPanel.add(Box.createVerticalStrut(8));
            }
        }

        scrollPane = new JScrollPane(contentPanel);
        scrollPane.setBorder(null);
        scrollPane.setBackground(new Color(30, 30, 34));
        scrollPane.getViewport().setBackground(new Color(30, 30, 34));
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        Component[] components = mainPanel.getComponents();
        for (int i = 1; i < components.length; i++) {
            mainPanel.remove(components[i]);
        }

        mainPanel.add(scrollPane, BorderLayout.CENTER);
        mainPanel.revalidate();
        mainPanel.repaint();

        SwingUtilities.invokeLater(() -> {
            pack();
            int width = Math.max(MIN_WIDTH, Math.min(getPreferredSize().width + 20, MAX_WIDTH));
            int height = Math.min(getPreferredSize().height, MAX_HEIGHT);
            setSize(width, height);
            positionWindow(initialX, initialY);
        });

        isFirstLoad = false;
    }

    private JPanel createPortCard(PortManager.PortInfo portInfo) {
        JPanel card = new JPanel(new BorderLayout(12, 0));
        card.setBackground(new Color(44, 44, 49));
        card.setBorder(BorderFactory.createEmptyBorder(11, 13, 11, 13));

        card.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { card.setBackground(new Color(50, 50, 56)); }
            public void mouseExited(MouseEvent e) { card.setBackground(new Color(44, 44, 49)); }
        });

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row1.setOpaque(false);
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel portLabel = new JLabel(":" + portInfo.port());
        portLabel.setForeground(new Color(129, 140, 248));
        portLabel.setFont(new Font("JetBrains Mono", Font.BOLD, 15));
        row1.add(portLabel);

        String displayName = getDisplayName(portInfo);
        if (displayName != null && !displayName.isEmpty()) {
            row1.add(Box.createHorizontalStrut(10));

            JLabel nameLabel = new JLabel(displayName);
            nameLabel.setForeground(new Color(235, 235, 240));
            nameLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
            row1.add(nameLabel);
        }

        infoPanel.add(row1);
        infoPanel.add(Box.createVerticalStrut(4));

        JLabel processLabel = new JLabel(portInfo.processName() + "   PID: " + portInfo.pid());
        processLabel.setForeground(new Color(135, 135, 140));
        processLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        processLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoPanel.add(processLabel);

        String path = portInfo.executablePath();
        if (path != null && !path.isEmpty() && !path.equals("N/A")) {
            infoPanel.add(Box.createVerticalStrut(3));

            JLabel pathLabel = new JLabel(path);
            pathLabel.setForeground(new Color(95, 95, 100));
            pathLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            pathLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            pathLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            pathLabel.addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { PortManager.openInExplorer(path); }
                public void mouseEntered(MouseEvent e) { pathLabel.setForeground(new Color(129, 140, 248)); }
                public void mouseExited(MouseEvent e) { pathLabel.setForeground(new Color(95, 95, 100)); }
            });

            infoPanel.add(pathLabel);
        }

        card.add(infoPanel, BorderLayout.CENTER);

        JButton killBtn = new JButton("Stop");
        killBtn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        killBtn.setForeground(Color.WHITE);
        killBtn.setBackground(new Color(190, 50, 50));
        killBtn.setPreferredSize(new Dimension(52, 28));
        killBtn.setBorder(BorderFactory.createEmptyBorder());
        killBtn.setFocusPainted(false);
        killBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        killBtn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { killBtn.setBackground(new Color(170, 40, 40)); }
            public void mouseExited(MouseEvent e) { killBtn.setBackground(new Color(190, 50, 50)); }
        });

        killBtn.addActionListener(e -> killProcess(portInfo));

        JPanel btnPanel = new JPanel(new GridBagLayout());
        btnPanel.setOpaque(false);
        btnPanel.add(killBtn);

        card.add(btnPanel, BorderLayout.EAST);

        return card;
    }

    private String getDisplayName(PortManager.PortInfo portInfo) {
        String mainClass = portInfo.getMainClass();
        if (mainClass != null && !mainClass.isEmpty()) {
            return mainClass;
        }

        String display = portInfo.getDisplayName();
        if (display != null && !display.equals("N/A") && !display.equals(portInfo.processName())) {
            return display;
        }

        return null;
    }

    private void killProcess(PortManager.PortInfo portInfo) {
        String displayName = getDisplayName(portInfo);
        String name = displayName != null ? displayName : portInfo.processName();

        int result = JOptionPane.showConfirmDialog(
                this,
                "Stop " + name + "?\nPort: " + portInfo.port() + " | PID: " + portInfo.pid(),
                Messages.get("ports.confirm.title"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (result == JOptionPane.YES_OPTION) {
            boolean killed = PortManager.killProcess(portInfo.pid());
            if (killed) {
                DevToolsApp.getInstance().getTrayManager().showNotification(
                        Messages.get("app.name"),
                        Messages.get("ports.killed")
                );
                showLoading();
                loadPortsAsync();
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        Messages.get("ports.kill.error"),
                        Messages.get("app.name"),
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }
}