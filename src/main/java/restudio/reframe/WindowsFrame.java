package restudio.reframe;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HMENU;
import com.sun.jna.platform.win32.WinDef.HRGN;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinDef.UINT_PTR;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinUser.HMONITOR;
import com.sun.jna.platform.win32.WinUser.MONITORINFO;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.IntBinaryOperator;
import java.util.function.IntSupplier;

import static com.sun.jna.platform.win32.WinUser.GWL_STYLE;
import static com.sun.jna.platform.win32.WinUser.MONITOR_DEFAULTTONEAREST;
import static com.sun.jna.platform.win32.WinUser.SC_MAXIMIZE;
import static com.sun.jna.platform.win32.WinUser.SC_MINIMIZE;
import static com.sun.jna.platform.win32.WinUser.SM_CXFRAME;
import static com.sun.jna.platform.win32.WinUser.SM_CXPADDEDBORDER;
import static com.sun.jna.platform.win32.WinUser.SM_CYFRAME;
import static com.sun.jna.platform.win32.WinUser.SM_MENUDROPALIGNMENT;
import static com.sun.jna.platform.win32.WinUser.SWP_FRAMECHANGED;
import static com.sun.jna.platform.win32.WinUser.SWP_NOACTIVATE;
import static com.sun.jna.platform.win32.WinUser.SWP_NOMOVE;
import static com.sun.jna.platform.win32.WinUser.SWP_NOSIZE;
import static com.sun.jna.platform.win32.WinUser.SWP_NOZORDER;
import static com.sun.jna.platform.win32.WinUser.WM_SIZE;
import static com.sun.jna.platform.win32.WinUser.WM_SYSCOMMAND;
import static com.sun.jna.platform.win32.WinUser.WS_MAXIMIZEBOX;
import static com.sun.jna.platform.win32.WinUser.WS_MINIMIZEBOX;
import static com.sun.jna.platform.win32.WinUser.WS_THICKFRAME;

final class WindowsFrame implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReFrame");
    private static final int WM_SETTINGCHANGE = 0x001A;
    private static final int WM_CANCELMODE = 0x001F;
    private static final int WM_GETMINMAXINFO = 0x0024;
    private static final int WM_WINDOWPOSCHANGED = 0x0047;
    private static final int WM_DISPLAYCHANGE = 0x007E;
    private static final int WM_NCDESTROY = 0x0082;
    private static final int WM_NCCALCSIZE = 0x0083;
    private static final int WM_NCHITTEST = 0x0084;
    private static final int WM_NCPAINT = 0x0085;
    private static final int WM_NCACTIVATE = 0x0086;
    private static final int WM_NCLBUTTONDOWN = 0x00A1;
    private static final int WM_NCLBUTTONUP = 0x00A2;
    private static final int WM_NCLBUTTONDBLCLK = 0x00A3;
    private static final int WM_NCUAHDRAWCAPTION = 0x00AE;
    private static final int WM_NCUAHDRAWFRAME = 0x00AF;
    private static final int WM_MOUSEMOVE = 0x0200;
    private static final int WM_LBUTTONUP = 0x0202;
    private static final int WM_CAPTURECHANGED = 0x0215;
    private static final int WM_DPICHANGED = 0x02E0;
    private static final int HTNOWHERE = 0;
    private static final int HTCLIENT = 1;
    private static final int HTCAPTION = 2;
    private static final int HTSYSMENU = 3;
    private static final int HTMINBUTTON = 8;
    private static final int HTMAXBUTTON = 9;
    private static final int HTLEFT = 10;
    private static final int HTRIGHT = 11;
    private static final int HTTOP = 12;
    private static final int HTTOPLEFT = 13;
    private static final int HTTOPRIGHT = 14;
    private static final int HTBOTTOM = 15;
    private static final int HTBOTTOMLEFT = 16;
    private static final int HTBOTTOMRIGHT = 17;
    private static final int HTCLOSE = 20;
    private static final int SC_SIZE = 0xF000;
    private static final int SC_MOVE = 0xF010;
    private static final int SC_CLOSE = 0xF060;
    private static final int SC_RESTORE = 0xF120;
    private static final int MF_ENABLED = 0;
    private static final int MF_GRAYED = 1;
    private static final int TPM_RIGHTBUTTON = 0x0002;
    private static final int TPM_RIGHTALIGN = 0x0008;
    private static final int TPM_RETURNCMD = 0x0100;
    private static final int DWMWA_WINDOW_CORNER_PREFERENCE = 33;
    private static final int DWMWCP_DEFAULT = 0;
    private static final int DWMWCP_DONOTROUND = 1;
    private static final int MIN_TRACK_WIDTH_OFFSET = 6 * Integer.BYTES;
    private static final int MIN_TRACK_HEIGHT_OFFSET = 7 * Integer.BYTES;
    private static final int FRAME_FLAGS = SWP_NOSIZE | SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_FRAMECHANGED;
    private static final UINT_PTR SUBCLASS_ID = new UINT_PTR(1);
    private static final ULONG_PTR SUBCLASS_DATA = new ULONG_PTR(0);
    private static final LPARAM NO_POSITION = new LPARAM(0);
    private static final LRESULT HANDLED = new LRESULT(0);
    private static final LRESULT ACTIVATED = new LRESULT(1);

    @FunctionalInterface
    interface IconHit {
        boolean test(int x, int y);
    }

    record Geometry(IntSupplier titleHeight, IntSupplier sideInset, IntSupplier bottomInset, IntBinaryOperator buttonAt, IconHit iconAt) {}

    private record Region(int left, int top, int right, int bottom) {}

    private interface Procedure extends StdCallLibrary.StdCallCallback {
        LRESULT callback(HWND window, int message, WPARAM wParam, LPARAM lParam, UINT_PTR id, ULONG_PTR data);
    }

    private interface Subclasses extends StdCallLibrary {
        Subclasses INSTANCE = Native.load("comctl32", Subclasses.class);

        boolean SetWindowSubclass(HWND window, Procedure procedure, UINT_PTR id, ULONG_PTR data);
        boolean RemoveWindowSubclass(HWND window, Procedure procedure, UINT_PTR id);
        LRESULT DefSubclassProc(HWND window, int message, WPARAM wParam, LPARAM lParam);
    }

    private interface WindowApi extends StdCallLibrary {
        WindowApi INSTANCE = Native.load("user32", WindowApi.class);

        boolean ScreenToClient(HWND window, POINT point);
        boolean ClientToScreen(HWND window, POINT point);
        HWND WindowFromPoint(POINT.ByValue point);
        boolean IsZoomed(HWND window);
        boolean IsIconic(HWND window);
        int GetDpiForWindow(HWND window);
        int GetSystemMetricsForDpi(int metric, int dpi);
        HWND SetCapture(HWND window);
        HWND GetCapture();
        boolean ReleaseCapture();
        HMENU GetSystemMenu(HWND window, boolean reset);
        int EnableMenuItem(HMENU menu, int command, int flags);
        int TrackPopupMenuEx(HMENU menu, int flags, int x, int y, HWND window, Pointer parameters);
    }

    private interface DwmApi extends StdCallLibrary {
        DwmApi INSTANCE = Native.load("dwmapi", DwmApi.class);

        int DwmSetWindowAttribute(HWND window, int attribute, IntByReference value, int size);
        boolean DwmDefWindowProc(HWND window, int message, WPARAM wParam, LPARAM lParam, Pointer result);
    }

    private final WindowAccess access;
    private final HWND window;
    private final Geometry geometry;
    private final Procedure procedure = this::windowProc;
    private final POINT hitPoint = new POINT();
    private final POINT cursor = new POINT();
    private final POINT.ByValue screenPoint = new POINT.ByValue();
    private final RECT client = new RECT();
    private final RECT proposed = new RECT();
    private final RECT windowBounds = new RECT();
    private final MONITORINFO monitor = new MONITORINFO();
    private final Memory dwmResult = new Memory(Native.POINTER_SIZE);
    private int resizeX;
    private int resizeY;
    private int pressedButton;
    private boolean installed;
    private boolean sharpCorners;
    private boolean updatingRegion;
    private boolean regionErrorLogged;
    private boolean callbackErrorLogged;
    private Region region;

    private WindowsFrame(WindowAccess access, HWND window, Geometry geometry) {
        this.access = access;
        this.window = window;
        this.geometry = geometry;
    }

    static WindowsFrame install(WindowAccess access, Geometry geometry) {
        long handle = access.windowsHandle();
        if (handle == 0) throw new IllegalStateException("Could not find the Windows window handle");
        WindowsFrame frame = new WindowsFrame(access, new HWND(Pointer.createConstant(handle)), geometry);
        frame.updateResizeBorders();
        User32.INSTANCE.GetClientRect(frame.window, frame.client);
        if (!Subclasses.INSTANCE.SetWindowSubclass(frame.window, frame.procedure, SUBCLASS_ID, SUBCLASS_DATA)) {
            throw new IllegalStateException("Could not install the Windows frame procedure");
        }
        frame.installed = true;
        try {
            frame.sharpCorners = frame.setCornerPreference(DWMWCP_DONOTROUND);
            frame.refreshFrame();
            frame.updateRegion();
            return frame;
        } catch (RuntimeException | LinkageError error) {
            try {
                frame.close();
            } catch (RuntimeException | LinkageError cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
    }

    boolean cursorPosition(double[] x, double[] y) {
        if (access.cursorCaptured() || !User32.INSTANCE.GetCursorPos(cursor)) return false;
        screenPoint.x = cursor.x;
        screenPoint.y = cursor.y;
        if (!window.equals(WindowApi.INSTANCE.WindowFromPoint(screenPoint))) return false;
        if (!WindowApi.INSTANCE.ScreenToClient(window, cursor)) return false;
        x[0] = cursor.x;
        y[0] = cursor.y;
        return true;
    }

    private LRESULT windowProc(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, UINT_PTR id, ULONG_PTR data) {
        try {
            switch (message) {
                case WM_NCCALCSIZE -> {
                    fitMaximized(lParam);
                    return HANDLED;
                }
                case WM_NCHITTEST -> {
                    if (access.cursorCaptured()) return new LRESULT(HTCLIENT);
                    long position = lParam.longValue();
                    hitPoint.x = (short) position;
                    hitPoint.y = (short) (position >> 16);
                    if (WindowApi.INSTANCE.ScreenToClient(window, hitPoint)) return new LRESULT(hitTest(hitPoint.x, hitPoint.y));
                }
                case WM_GETMINMAXINFO -> {
                    LRESULT result = Subclasses.INSTANCE.DefSubclassProc(hwnd, message, wParam, lParam);
                    applyMinimumSize(lParam);
                    return result;
                }
                case WM_NCPAINT -> {
                    return paintNonClient(hwnd, message, wParam, lParam, HANDLED);
                }
                case WM_NCACTIVATE -> {
                    return paintNonClient(hwnd, message, wParam, lParam, ACTIVATED);
                }
                case WM_NCUAHDRAWCAPTION, WM_NCUAHDRAWFRAME -> {
                    return HANDLED;
                }
                case WM_NCLBUTTONDOWN, WM_NCLBUTTONDBLCLK -> {
                    int hit = wParam.intValue();
                    if (hit == HTMINBUTTON || hit == HTMAXBUTTON || hit == HTCLOSE || hit == HTSYSMENU) {
                        pressedButton = hit;
                        WindowApi.INSTANCE.SetCapture(window);
                        return HANDLED;
                    }
                }
                case WM_NCLBUTTONUP, WM_LBUTTONUP -> {
                    if (pressedButton != HTNOWHERE) {
                        releaseButton(message, lParam);
                        return HANDLED;
                    }
                }
                case WM_MOUSEMOVE -> {
                    if (pressedButton != HTNOWHERE) return HANDLED;
                }
                case WM_CANCELMODE -> cancelPress();
                case WM_CAPTURECHANGED -> pressedButton = HTNOWHERE;
                case WM_SIZE -> User32.INSTANCE.GetClientRect(window, client);
                case WM_DPICHANGED, WM_SETTINGCHANGE, WM_DISPLAYCHANGE, WM_WINDOWPOSCHANGED -> {
                    if (message != WM_WINDOWPOSCHANGED) updateResizeBorders();
                    LRESULT result = Subclasses.INSTANCE.DefSubclassProc(hwnd, message, wParam, lParam);
                    updateRegion();
                    return result;
                }
                case WM_NCDESTROY -> removeSubclass();
            }
        } catch (RuntimeException | LinkageError error) {
            if (!callbackErrorLogged) {
                callbackErrorLogged = true;
                LOGGER.warn("Windows frame message handling failed", error);
            }
        }
        return Subclasses.INSTANCE.DefSubclassProc(hwnd, message, wParam, lParam);
    }

    private LRESULT paintNonClient(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, LRESULT fallback) {
        try {
            if (!DwmApi.INSTANCE.DwmDefWindowProc(hwnd, message, wParam, lParam, dwmResult)) return fallback;
            return new LRESULT(Native.POINTER_SIZE == Long.BYTES ? dwmResult.getLong(0) : dwmResult.getInt(0));
        } catch (LinkageError error) {
            return fallback;
        }
    }

    private void updateRegion() {
        if (!installed || updatingRegion || WindowApi.INSTANCE.IsIconic(window)) return;
        updatingRegion = true;
        HRGN handle = null;
        try {
            if (!User32.INSTANCE.GetWindowRect(window, windowBounds)) throw new IllegalStateException("Could not read the Windows frame bounds");
            int left = 0;
            int top = 0;
            int right = windowBounds.right - windowBounds.left;
            int bottom = windowBounds.bottom - windowBounds.top;
            if (WindowApi.INSTANCE.IsZoomed(window) && readMonitor(windowBounds)) {
                left = Math.max(left, monitor.rcWork.left - windowBounds.left);
                top = Math.max(top, monitor.rcWork.top - windowBounds.top);
                right = Math.min(right, monitor.rcWork.right - windowBounds.left);
                bottom = Math.min(bottom, monitor.rcWork.bottom - windowBounds.top);
            }
            if (right <= left || bottom <= top) return;
            Region next = new Region(left, top, right, bottom);
            if (next.equals(region)) return;
            handle = GDI32.INSTANCE.CreateRectRgn(left, top, right, bottom);
            if (handle == null || User32.INSTANCE.SetWindowRgn(window, handle, true) == 0) {
                throw new IllegalStateException("Could not apply the rectangular Windows region");
            }
            handle = null;
            region = next;
        } catch (RuntimeException | LinkageError error) {
            clearRegion();
            if (!regionErrorLogged) {
                regionErrorLogged = true;
                LOGGER.warn("Windows frame could not use sharp corners", error);
            }
        } finally {
            if (handle != null) GDI32.INSTANCE.DeleteObject(handle);
            updatingRegion = false;
        }
    }

    private void clearRegion() {
        if (region != null && User32.INSTANCE.SetWindowRgn(window, null, false) != 0) region = null;
    }

    private boolean readMonitor(RECT bounds) {
        HMONITOR nearest = User32.INSTANCE.MonitorFromRect(bounds, MONITOR_DEFAULTTONEAREST);
        return nearest != null && User32.INSTANCE.GetMonitorInfo(nearest, monitor).booleanValue();
    }

    private void fitMaximized(LPARAM lParam) {
        if (lParam.longValue() == 0 || !WindowApi.INSTANCE.IsZoomed(window)) return;
        Pointer bounds = new Pointer(lParam.longValue());
        proposed.left = bounds.getInt(0);
        proposed.top = bounds.getInt(4);
        proposed.right = bounds.getInt(8);
        proposed.bottom = bounds.getInt(12);
        if (!readMonitor(proposed)) return;
        int left = Math.max(proposed.left, monitor.rcWork.left);
        int top = Math.max(proposed.top, monitor.rcWork.top);
        int right = Math.min(proposed.right, monitor.rcWork.right);
        int bottom = Math.min(proposed.bottom, monitor.rcWork.bottom);
        if (right <= left || bottom <= top) return;
        bounds.setInt(0, left);
        bounds.setInt(4, top);
        bounds.setInt(8, right);
        bounds.setInt(12, bottom);
    }

    private void applyMinimumSize(LPARAM lParam) {
        if (lParam.longValue() == 0) return;
        Pointer limits = new Pointer(lParam.longValue());
        limits.setInt(MIN_TRACK_WIDTH_OFFSET, Math.max(limits.getInt(MIN_TRACK_WIDTH_OFFSET), Frame.MIN_WIDTH));
        limits.setInt(MIN_TRACK_HEIGHT_OFFSET, Math.max(limits.getInt(MIN_TRACK_HEIGHT_OFFSET), Frame.MIN_HEIGHT));
    }

    private int hitTest(int x, int y) {
        if (x < 0 || y < 0 || x >= client.right || y >= client.bottom) return HTNOWHERE;
        int titleHeight = geometry.titleHeight().getAsInt();
        int sideInset = geometry.sideInset().getAsInt();
        int bottomInset = geometry.bottomInset().getAsInt();
        if (y >= titleHeight && y < client.bottom - bottomInset && x >= sideInset && x < client.right - sideInset) return HTCLIENT;

        boolean resizable = access.resizable();
        if (resizable && !WindowApi.INSTANCE.IsZoomed(window)) {
            int horizontal = Math.min(resizeX, sideInset);
            boolean left = x < horizontal;
            boolean right = x >= client.right - horizontal;
            if (y < Math.min(resizeY, sideInset)) {
                return x < resizeX ? HTTOPLEFT : x >= client.right - resizeX ? HTTOPRIGHT : HTTOP;
            }
            if (y >= client.bottom - Math.min(resizeY, bottomInset)) {
                return x < resizeX ? HTBOTTOMLEFT : x >= client.right - resizeX ? HTBOTTOMRIGHT : HTBOTTOM;
            }
            if (left) return HTLEFT;
            if (right) return HTRIGHT;
        }
        if (y >= titleHeight) return HTCLIENT;
        if (geometry.iconAt().test(x, y)) return HTSYSMENU;
        return switch (geometry.buttonAt().applyAsInt(x, y)) {
            case 0 -> HTMINBUTTON;
            case 1 -> resizable ? HTMAXBUTTON : HTCLIENT;
            case 2 -> HTCLOSE;
            default -> HTCAPTION;
        };
    }

    private void releaseButton(int message, LPARAM lParam) {
        int pressed = pressedButton;
        cancelPress();
        long position = lParam.longValue();
        hitPoint.x = (short) position;
        hitPoint.y = (short) (position >> 16);
        if (message == WM_NCLBUTTONUP && !WindowApi.INSTANCE.ScreenToClient(window, hitPoint)) return;
        if (hitTest(hitPoint.x, hitPoint.y) != pressed) return;
        if (pressed == HTSYSMENU) {
            showSystemMenu();
            return;
        }
        int command = switch (pressed) {
            case HTMINBUTTON -> SC_MINIMIZE;
            case HTMAXBUTTON -> WindowApi.INSTANCE.IsZoomed(window) ? SC_RESTORE : SC_MAXIMIZE;
            case HTCLOSE -> SC_CLOSE;
            default -> throw new IllegalStateException("Invalid Windows caption button");
        };
        User32.INSTANCE.PostMessage(window, WM_SYSCOMMAND, new WPARAM(command), NO_POSITION);
    }

    private void showSystemMenu() {
        WindowApi api = WindowApi.INSTANCE;
        HMENU menu = api.GetSystemMenu(window, false);
        if (menu == null) return;
        POINT anchor = new POINT(geometry.sideInset().getAsInt(), geometry.titleHeight().getAsInt());
        if (!api.ClientToScreen(window, anchor)) return;

        int style = User32.INSTANCE.GetWindowLong(window, GWL_STYLE);
        boolean maximized = api.IsZoomed(window);
        boolean minimized = api.IsIconic(window);
        boolean restored = !maximized && !minimized;
        enableMenuItem(menu, SC_RESTORE, !restored);
        enableMenuItem(menu, SC_MOVE, !maximized);
        enableMenuItem(menu, SC_SIZE, restored && (style & WS_THICKFRAME) != 0);
        enableMenuItem(menu, SC_MINIMIZE, !minimized && (style & WS_MINIMIZEBOX) != 0);
        enableMenuItem(menu, SC_MAXIMIZE, !maximized && (style & WS_MAXIMIZEBOX) != 0);

        int flags = TPM_RETURNCMD | TPM_RIGHTBUTTON;
        if (User32.INSTANCE.GetSystemMetrics(SM_MENUDROPALIGNMENT) != 0) flags |= TPM_RIGHTALIGN;
        int command = api.TrackPopupMenuEx(menu, flags, anchor.x, anchor.y, window, null);
        if (command != 0 && installed) User32.INSTANCE.PostMessage(window, WM_SYSCOMMAND, new WPARAM(command), NO_POSITION);
    }

    private static void enableMenuItem(HMENU menu, int command, boolean enabled) {
        WindowApi.INSTANCE.EnableMenuItem(menu, command, enabled ? MF_ENABLED : MF_GRAYED);
    }

    private void cancelPress() {
        if (pressedButton == HTNOWHERE) return;
        pressedButton = HTNOWHERE;
        if (window.equals(WindowApi.INSTANCE.GetCapture())) WindowApi.INSTANCE.ReleaseCapture();
    }

    private void updateResizeBorders() {
        try {
            int dpi = Math.max(96, WindowApi.INSTANCE.GetDpiForWindow(window));
            int padding = WindowApi.INSTANCE.GetSystemMetricsForDpi(SM_CXPADDEDBORDER, dpi);
            resizeX = WindowApi.INSTANCE.GetSystemMetricsForDpi(SM_CXFRAME, dpi) + padding;
            resizeY = WindowApi.INSTANCE.GetSystemMetricsForDpi(SM_CYFRAME, dpi) + padding;
        } catch (UnsatisfiedLinkError error) {
            int padding = User32.INSTANCE.GetSystemMetrics(SM_CXPADDEDBORDER);
            resizeX = User32.INSTANCE.GetSystemMetrics(SM_CXFRAME) + padding;
            resizeY = User32.INSTANCE.GetSystemMetrics(SM_CYFRAME) + padding;
        }
    }

    private void refreshFrame() {
        if (!User32.INSTANCE.SetWindowPos(window, null, 0, 0, 0, 0, FRAME_FLAGS)) {
            throw new IllegalStateException("Could not recalculate the Windows frame");
        }
    }

    private boolean setCornerPreference(int preference) {
        try {
            return DwmApi.INSTANCE.DwmSetWindowAttribute(window, DWMWA_WINDOW_CORNER_PREFERENCE, new IntByReference(preference), Integer.BYTES) >= 0;
        } catch (LinkageError error) {
            LOGGER.debug("Windows corner preferences are unavailable", error);
            return false;
        }
    }

    private boolean removeSubclass() {
        if (!installed) return false;
        cancelPress();
        if (!Subclasses.INSTANCE.RemoveWindowSubclass(window, procedure, SUBCLASS_ID)) {
            throw new IllegalStateException("Could not remove the Windows frame procedure");
        }
        installed = false;
        return true;
    }

    @Override
    public void close() {
        if (!removeSubclass()) return;
        clearRegion();
        if (sharpCorners) {
            setCornerPreference(DWMWCP_DEFAULT);
            sharpCorners = false;
        }
        refreshFrame();
    }
}
