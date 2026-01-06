package uz.khoshimjonov.devtools.ui;

import uz.khoshimjonov.devtools.DevToolsApp;
import uz.khoshimjonov.devtools.i18n.Messages;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class TrayManager {

    private TrayIcon trayIcon;
    private SystemTray tray;
    private PortsPopupWindow portsWindow;

    public void init() {
        if (!SystemTray.isSupported()) {
            return;
        }

        tray = SystemTray.getSystemTray();

        try {
            Image trayImage = createMultiResolutionTrayIcon();
            trayIcon = new TrayIcon(trayImage, Messages.get("app.name"));
            trayIcon.setImageAutoSize(false);

            trayIcon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        togglePortsPopup();
                    } else if (e.getButton() == MouseEvent.BUTTON3) {
                        showContextMenu();
                    }
                }
            });

            tray.add(trayIcon);
        } catch (Exception e) {
            e.printStackTrace();
            createFallbackTrayIcon();
        }
    }

    private Image createMultiResolutionTrayIcon() throws Exception {
        BufferedImage source = ImageIO.read(
                Objects.requireNonNull(getClass().getResource("/images/app.png"))
        );

        int[] sizes = {16, 20, 24, 32, 40, 48, 64};
        List<Image> images = new ArrayList<>();

        for (int size : sizes) {
            images.add(scaleImage(source, size));
        }

        return new BaseMultiResolutionImage(images.toArray(new Image[0]));
    }

    private BufferedImage scaleImage(BufferedImage source, int size) {
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = scaled.createGraphics();

        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2d.drawImage(source, 0, 0, size, size, null);
        g2d.dispose();

        return scaled;
    }

    private void createFallbackTrayIcon() {
        try {
            int size = 16;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = image.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2d.setColor(new Color(99, 102, 241));
            g2d.fillRoundRect(0, 0, size, size, 4, 4);

            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
            g2d.drawString("D", 4, 12);

            g2d.dispose();

            trayIcon = new TrayIcon(image, Messages.get("app.name"));
            trayIcon.setImageAutoSize(true);

            trayIcon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1) {
                        togglePortsPopup();
                    } else if (e.getButton() == MouseEvent.BUTTON3) {
                        showContextMenu();
                    }
                }
            });

            tray.add(trayIcon);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void togglePortsPopup() {
        if (portsWindow != null && portsWindow.isVisible()) {
            portsWindow.dispose();
            portsWindow = null;
            return;
        }

        Point mouseLocation = MouseInfo.getPointerInfo().getLocation();
        portsWindow = new PortsPopupWindow(mouseLocation.x, mouseLocation.y);
        portsWindow.setVisible(true);
    }

    private void showContextMenu() {
        JPopupMenu popup = createContextMenu();

        Point mouseLocation = MouseInfo.getPointerInfo().getLocation();

        JDialog dummyDialog = new JDialog();
        dummyDialog.setUndecorated(true);
        dummyDialog.setSize(1, 1);
        dummyDialog.setLocation(mouseLocation);
        dummyDialog.setVisible(true);

        popup.show(dummyDialog, 0, 0);

        popup.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {}
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                dummyDialog.dispose();
            }
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
                dummyDialog.dispose();
            }
        });
    }

    private JPopupMenu createContextMenu() {
        JPopupMenu popup = new JPopupMenu();
        popup.setBackground(new Color(38, 38, 42));
        popup.setBorder(BorderFactory.createLineBorder(new Color(55, 55, 60), 1));

        JMenuItem settingsItem = createMenuItem(Messages.get("menu.settings"));
        settingsItem.addActionListener(e -> {
            SwingUtilities.invokeLater(() -> {
                SettingsDialog dialog = new SettingsDialog(null);
                dialog.setVisible(true);
            });
        });
        popup.add(settingsItem);

        popup.addSeparator();

        JMenuItem exitItem = createMenuItem(Messages.get("menu.exit"));
        exitItem.addActionListener(e -> DevToolsApp.getInstance().shutdown());
        popup.add(exitItem);

        return popup;
    }

    private JMenuItem createMenuItem(String text) {
        JMenuItem item = new JMenuItem(text);
        item.setBackground(new Color(38, 38, 42));
        item.setForeground(new Color(229, 229, 229));
        item.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        item.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return item;
    }

    public void rebuild() {
        if (tray != null && trayIcon != null) {
            tray.remove(trayIcon);
        }
        init();
    }

    public void showNotification(String title, String message) {
        if (trayIcon != null) {
            trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
        }
    }

    public void closePortsWindow() {
        if (portsWindow != null) {
            portsWindow.dispose();
            portsWindow = null;
        }
    }
}