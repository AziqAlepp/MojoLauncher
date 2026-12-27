package git.artdeell.mojo.input.keyboard;

import android.view.KeyEvent;

/**
 * ASTRA: the on-screen keyboard describes its keys with GLFW key codes, but the game input path
 * (PLATFORM.sendKeyEvent, the same one the control buttons use) takes Android KeyEvent codes.
 * This class converts one into the other and also tells which character a key types.
 */
final class AstraKeyCodes {
    private AstraKeyCodes() {
    }

    /** Returns KeyEvent.KEYCODE_UNKNOWN (0) for a key that has no Android equivalent */
    static int toAndroid(int glfw) {
        if (glfw >= 'A' && glfw <= 'Z') return KeyEvent.KEYCODE_A + (glfw - 'A');
        if (glfw >= '0' && glfw <= '9') return KeyEvent.KEYCODE_0 + (glfw - '0');
        if (glfw >= 290 && glfw <= 301) return KeyEvent.KEYCODE_F1 + (glfw - 290);
        if (glfw >= 320 && glfw <= 329) return KeyEvent.KEYCODE_NUMPAD_0 + (glfw - 320);
        switch (glfw) {
            case ' ': return KeyEvent.KEYCODE_SPACE;
            case '\'': return KeyEvent.KEYCODE_APOSTROPHE;
            case ',': return KeyEvent.KEYCODE_COMMA;
            case '-': return KeyEvent.KEYCODE_MINUS;
            case '.': return KeyEvent.KEYCODE_PERIOD;
            case '/': return KeyEvent.KEYCODE_SLASH;
            case ';': return KeyEvent.KEYCODE_SEMICOLON;
            case '=': return KeyEvent.KEYCODE_EQUALS;
            case '[': return KeyEvent.KEYCODE_LEFT_BRACKET;
            case '\\': return KeyEvent.KEYCODE_BACKSLASH;
            case ']': return KeyEvent.KEYCODE_RIGHT_BRACKET;
            case '`': return KeyEvent.KEYCODE_GRAVE;
            case 256: return KeyEvent.KEYCODE_ESCAPE;
            case 257: return KeyEvent.KEYCODE_ENTER;
            case 258: return KeyEvent.KEYCODE_TAB;
            case 259: return KeyEvent.KEYCODE_DEL;
            case 260: return KeyEvent.KEYCODE_INSERT;
            case 261: return KeyEvent.KEYCODE_FORWARD_DEL;
            case 262: return KeyEvent.KEYCODE_DPAD_RIGHT;
            case 263: return KeyEvent.KEYCODE_DPAD_LEFT;
            case 264: return KeyEvent.KEYCODE_DPAD_DOWN;
            case 265: return KeyEvent.KEYCODE_DPAD_UP;
            case 266: return KeyEvent.KEYCODE_PAGE_UP;
            case 267: return KeyEvent.KEYCODE_PAGE_DOWN;
            case 268: return KeyEvent.KEYCODE_MOVE_HOME;
            case 269: return KeyEvent.KEYCODE_MOVE_END;
            case 280: return KeyEvent.KEYCODE_CAPS_LOCK;
            case 281: return KeyEvent.KEYCODE_SCROLL_LOCK;
            case 282: return KeyEvent.KEYCODE_NUM_LOCK;
            case 283: return KeyEvent.KEYCODE_SYSRQ;
            case 284: return KeyEvent.KEYCODE_BREAK;
            case 330: return KeyEvent.KEYCODE_NUMPAD_DOT;
            case 331: return KeyEvent.KEYCODE_NUMPAD_DIVIDE;
            case 332: return KeyEvent.KEYCODE_NUMPAD_MULTIPLY;
            case 333: return KeyEvent.KEYCODE_NUMPAD_SUBTRACT;
            case 334: return KeyEvent.KEYCODE_NUMPAD_ADD;
            case 335: return KeyEvent.KEYCODE_NUMPAD_ENTER;
            case 340: return KeyEvent.KEYCODE_SHIFT_LEFT;
            case 341: return KeyEvent.KEYCODE_CTRL_LEFT;
            case 342: return KeyEvent.KEYCODE_ALT_LEFT;
            case 344: return KeyEvent.KEYCODE_SHIFT_RIGHT;
            case 345: return KeyEvent.KEYCODE_CTRL_RIGHT;
            case 346: return KeyEvent.KEYCODE_ALT_RIGHT;
            default: return KeyEvent.KEYCODE_UNKNOWN;
        }
    }

    /** Shift, Ctrl, Alt and Caps stay on until tapped again, so they can be combined with other keys */
    static boolean isSticky(int glfw) {
        return glfw == 340 || glfw == 341 || glfw == 342 || glfw == 344 || glfw == 345 || glfw == 346 || glfw == 280;
    }

    /** The launcher only tracks the left modifier keys, so the right ones are reported as the left ones */
    static int modifierKey(int androidKey) {
        switch (androidKey) {
            case KeyEvent.KEYCODE_SHIFT_RIGHT: return KeyEvent.KEYCODE_SHIFT_LEFT;
            case KeyEvent.KEYCODE_CTRL_RIGHT: return KeyEvent.KEYCODE_CTRL_LEFT;
            case KeyEvent.KEYCODE_ALT_RIGHT: return KeyEvent.KEYCODE_ALT_LEFT;
            default: return androidKey;
        }
    }

    /** The character this key types with a US layout, or 0 if it types nothing (Esc, arrows, F keys...) */
    static char charFor(int glfw, boolean shift, boolean caps) {
        if (glfw >= 'A' && glfw <= 'Z') {
            return (shift ^ caps) ? (char) glfw : (char) (glfw + 32);
        }
        if (glfw == ' ') return ' ';
        if (glfw >= '0' && glfw <= '9') {
            return shift ? ")!@#$%^&*(".charAt(glfw - '0') : (char) glfw;
        }
        switch (glfw) {
            case '\'': return shift ? '"' : '\'';
            case ',': return shift ? '<' : ',';
            case '-': return shift ? '_' : '-';
            case '.': return shift ? '>' : '.';
            case '/': return shift ? '?' : '/';
            case ';': return shift ? ':' : ';';
            case '=': return shift ? '+' : '=';
            case '[': return shift ? '{' : '[';
            case '\\': return shift ? '|' : '\\';
            case ']': return shift ? '}' : ']';
            case '`': return shift ? '~' : '`';
            default: return 0;
        }
    }
}
