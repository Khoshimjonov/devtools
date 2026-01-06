package uz.khoshimjonov.devtools.hotkey;

import uz.khoshimjonov.devtools.DevToolsApp;
import uz.khoshimjonov.devtools.config.AppConfig;
import uz.khoshimjonov.devtools.ui.FormatterWindow;
import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.NativeHookException;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.KeyEvent;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GlobalHotkeyManager implements NativeKeyListener {

    private static final int VC_ALT_L = NativeKeyEvent.VC_ALT;
    private static final int VC_ALT_R = 0x0E38;
    private static final int VC_SHIFT_L = NativeKeyEvent.VC_SHIFT;
    private static final int VC_SHIFT_R = 0x0E36;
    private static final int VC_CTRL_L = NativeKeyEvent.VC_CONTROL;
    private static final int VC_CTRL_R = 0x0E1D;

    private volatile boolean altPressed = false;
    private volatile boolean shiftPressed = false;
    private volatile boolean ctrlPressed = false;
    private volatile boolean processing = false;
    private volatile boolean isRegistered = false;

    public void start() {
        try {
            Logger logger = Logger.getLogger(GlobalScreen.class.getPackage().getName());
            logger.setLevel(Level.OFF);
            logger.setUseParentHandlers(false);

            if (!GlobalScreen.isNativeHookRegistered()) {
                GlobalScreen.registerNativeHook();
            }

            GlobalScreen.addNativeKeyListener(this);
            isRegistered = true;

        } catch (NativeHookException e) {
            e.printStackTrace();
        }
    }

    public void stop() {
        try {
            if (isRegistered) {
                GlobalScreen.removeNativeKeyListener(this);
                isRegistered = false;
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void nativeKeyPressed(NativeKeyEvent e) {
        int keyCode = e.getKeyCode();

        if (keyCode == VC_ALT_L || keyCode == VC_ALT_R) {
            altPressed = true;
            return;
        }
        if (keyCode == VC_SHIFT_L || keyCode == VC_SHIFT_R) {
            shiftPressed = true;
            return;
        }
        if (keyCode == VC_CTRL_L || keyCode == VC_CTRL_R) {
            ctrlPressed = true;
            return;
        }

        checkHotkey(keyCode);
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        int keyCode = e.getKeyCode();

        if (keyCode == VC_ALT_L || keyCode == VC_ALT_R) {
            altPressed = false;
        } else if (keyCode == VC_SHIFT_L || keyCode == VC_SHIFT_R) {
            shiftPressed = false;
        } else if (keyCode == VC_CTRL_L || keyCode == VC_CTRL_R) {
            ctrlPressed = false;
        }
    }

    @Override
    public void nativeKeyTyped(NativeKeyEvent e) {
    }

    private void checkHotkey(int keyCode) {
        if (processing) {
            return;
        }

        AppConfig config = DevToolsApp.getInstance().getConfig();

        boolean altRequired = config.isRequireAlt();
        boolean shiftRequired = config.isRequireShift();
        boolean ctrlRequired = config.isRequireCtrl();
        int requiredKeyCode = config.getNativeKeyCode();

        boolean modifiersMatch = (altPressed == altRequired) &&
                (shiftPressed == shiftRequired) &&
                (ctrlPressed == ctrlRequired);

        if (keyCode == requiredKeyCode && modifiersMatch) {
            processing = true;
            handleFormatHotkey();
        }
    }

    private void handleFormatHotkey() {
        new Thread(() -> {
            try {
                Thread.sleep(50);

                String originalClipboard = getClipboardText();

                simulateCopy();

                Thread.sleep(200);

                String selectedText = getClipboardText();

                String textToFormat = null;

                if (selectedText != null && !selectedText.isEmpty()) {
                    if (originalClipboard == null || !selectedText.equals(originalClipboard)) {
                        textToFormat = selectedText;
                    } else {
                        textToFormat = originalClipboard;
                    }
                } else if (originalClipboard != null && !originalClipboard.isEmpty()) {
                    textToFormat = originalClipboard;
                }

                if (textToFormat != null && !textToFormat.isEmpty()) {
                    final String finalText = textToFormat;
                    SwingUtilities.invokeLater(() -> {
                        FormatterWindow window = new FormatterWindow(finalText);
                        window.setVisible(true);
                        window.toFront();
                        window.requestFocus();
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                processing = false;
            }
        }).start();
    }

    private void simulateCopy() {
        try {
            Robot robot = new Robot();

            robot.keyRelease(KeyEvent.VK_ALT);
            robot.keyRelease(KeyEvent.VK_SHIFT);
            robot.keyRelease(KeyEvent.VK_CONTROL);

            Thread.sleep(30);

            robot.keyPress(KeyEvent.VK_CONTROL);
            Thread.sleep(20);
            robot.keyPress(KeyEvent.VK_C);
            Thread.sleep(30);
            robot.keyRelease(KeyEvent.VK_C);
            Thread.sleep(20);
            robot.keyRelease(KeyEvent.VK_CONTROL);
        } catch (Exception ignored) {
        }
    }

    private String getClipboardText() {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();

                if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                    return (String) clipboard.getData(DataFlavor.stringFlavor);
                }
            } catch (IllegalStateException e) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ignored) {
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}