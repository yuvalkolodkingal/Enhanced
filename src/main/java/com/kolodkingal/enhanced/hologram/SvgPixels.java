package com.kolodkingal.enhanced.hologram;
//#norenames

import org.jetbrains.annotations.Nullable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns an SVG drawing into a picture for a hologram: of big pixels (3.46, {@link #read}), or as sharp as it is (3.47,
 * {@link #sharp}). It reads what drawing programs write for a logo:
 * paths, rectangles, circles, ellipses, lines, polygons, groups, {@code <use>}, transforms, fills, strokes, opacity, style
 * attributes and simple style sheets; a gradient becomes its middle colour. Letters ({@code <text>}), pictures, filters,
 * masks and clips are left out. The drawing is cut to what is drawn, and each pixel takes the colour most of it is covered
 * with, not a mixture, so the edges are clean.
 *
 * <p>The file comes from outside, so it never reaches another file or the network (no document type, no entities), and
 * there is an end to how much it may hold. Nothing in here needs the game.
 */
public final class SvgPixels {
    /** The longest drawing that is read, in characters. */
    public static final int MAX_CHARS = 4_000_000;
    private static final int MAX_ELEMENTS = 20_000;
    private static final int MAX_DEPTH = 64;
    /** Each pixel is looked at in so many places a side. */
    private static final int FINE = 8;
    /** The same, for a sharp drawing: its edges have so many steps, times itself. */
    private static final int FINE_SHARP = 4;
    /** How much of a pixel must be covered for it to be there. */
    private static final double COVERED = 0.36;
    private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");
    private static final Pattern CALL = Pattern.compile("([a-zA-Z]+)\\s*\\(([^)]*)\\)");
    private static final Pattern RULE = Pattern.compile("([^{}]+)\\{([^}]*)}");

    private record Painted(Shape shape, boolean evenOdd, int rgb, double alpha) {
    }

    private record Style(Map<String, String> values) {
        String get(String key, String otherwise) {
            return values.getOrDefault(key, otherwise);
        }
    }

    private final List<Painted> painted = new ArrayList<>();
    private final Map<String, Element> byId = new HashMap<>();
    private final List<Map.Entry<String, Map<String, String>>> sheet = new ArrayList<>();
    private int elements;

    private SvgPixels() {
    }

    /** The drawing as a picture {@code side} pixels on its longer side, or null when nothing in it can be drawn. */
    @Nullable
    public static PixelPicture read(String svg, int side) {
        SvgPixels reader = reader(svg);
        if (reader == null) {
            return null;
        }
        PixelPicture.Raw raw = reader.pixels(Math.max(1, Math.min(PixelPicture.MAX_SIDE, side)), false);
        PixelPicture picture = raw == null ? null : PixelPicture.of(raw.width(), raw.height(), raw.argb());
        return picture == null || picture.isEmpty() ? null : picture;
    }

    /** The drawing with smooth edges, {@link PixelPicture#SHARP_SIDE} on its longer side, or null when nothing in it can be drawn. */
    @Nullable
    public static PixelPicture.Raw sharp(String svg) {
        SvgPixels reader = reader(svg);
        return reader == null ? null : reader.pixels(PixelPicture.SHARP_SIDE, true);
    }

    @Nullable
    private static SvgPixels reader(String svg) {
        if (svg == null || svg.length() > MAX_CHARS) {
            return null;
        }
        try {
            SvgPixels reader = new SvgPixels();
            Element root = parse(svg);
            reader.collect(root, 0);
            reader.element(root, new AffineTransform(), new Style(Map.of()), 1.0, 0, true);
            return reader;
        } catch (Exception | StackOverflowError e) {
            return null; // (not an SVG, or not a sound one)
        }
    }

    private static Element parse(String svg) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(null);
        builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        // (drawing programs write a document type; it is taken out with all it declares, so that nothing is fetched)
        String text = svg.startsWith("\uFEFF") ? svg.substring(1) : svg;
        int from = text.indexOf("<!DOCTYPE");
        if (from >= 0) {
            int bracket = text.indexOf('[', from);
            int close = text.indexOf('>', from);
            if (bracket >= 0 && bracket < close) {
                close = text.indexOf('>', text.indexOf(']', bracket));
            }
            Map<String, String> entities = new HashMap<>();
            Matcher m = Pattern.compile("<!ENTITY\\s+([\\w.-]+)\\s+\"([^\"<&]{0,200})\"").matcher(text.substring(from, close + 1));
            while (m.find()) {
                entities.put(m.group(1), m.group(2));
            }
            text = text.substring(0, from) + text.substring(close + 1);
            for (Map.Entry<String, String> e : entities.entrySet()) {
                text = text.replace("&" + e.getKey() + ";", e.getValue());
                if (text.length() > MAX_CHARS) {
                    throw new IllegalArgumentException("too long");
                }
            }
        }
        Document document = builder.parse(new InputSource(new StringReader(text.trim())));
        Element root = document.getDocumentElement();
        if (!"svg".equals(name(root))) {
            throw new IllegalArgumentException("no svg");
        }
        return root;
    }

    private static String name(Element e) {
        String name = e.getTagName();
        return name.substring(name.indexOf(':') + 1);
    }

    /** The elements with a name, and the style sheets, wherever they stand. */
    private void collect(Element e, int depth) {
        if (++elements > MAX_ELEMENTS || depth > MAX_DEPTH) {
            throw new IllegalArgumentException("too much");
        }
        if (e.hasAttribute("id")) {
            byId.putIfAbsent(e.getAttribute("id"), e);
        }
        if (name(e).equals("style")) {
            Matcher m = RULE.matcher(e.getTextContent().replaceAll("(?s)/\\*.*?\\*/", ""));
            while (m.find()) {
                for (String selector : m.group(1).split(",")) {
                    sheet.add(Map.entry(selector.trim(), declarations(m.group(2))));
                }
            }
        }
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element child) {
                collect(child, depth + 1);
            }
        }
    }

    private static Map<String, String> declarations(String css) {
        Map<String, String> out = new HashMap<>();
        for (String one : css.split(";")) {
            int colon = one.indexOf(':');
            if (colon > 0) {
                out.put(one.substring(0, colon).trim(), one.substring(colon + 1).replace("!important", "").trim());
            }
        }
        return out;
    }

    private static final String[] INHERITED = {"fill", "stroke", "stroke-width", "fill-rule", "fill-opacity", "stroke-opacity", "color",
            "stroke-linecap", "stroke-linejoin", "stroke-miterlimit", "visibility"};
    private static final String[] OWN = {"display", "opacity", "stop-color", "stop-opacity"};

    private Style style(Element e, Style parent) {
        Map<String, String> values = new HashMap<>();
        for (String key : INHERITED) {
            if (parent.values.containsKey(key)) {
                values.put(key, parent.values.get(key));
            }
        }
        for (String[] keys : new String[][] {INHERITED, OWN}) {
            for (String key : keys) {
                if (e.hasAttribute(key)) {
                    put(values, key, e.getAttribute(key), parent);
                }
            }
        }
        List<String> classes = Arrays.asList(e.getAttribute("class").trim().split("\\s+"));
        for (Map.Entry<String, Map<String, String>> rule : sheet) {
            String s = rule.getKey();
            if (s.equals("*") || s.equals(name(e)) || s.startsWith("#") && s.substring(1).equals(e.getAttribute("id"))
                    || s.startsWith(".") && classes.contains(s.substring(1))
                    || s.startsWith(name(e) + ".") && classes.contains(s.substring(name(e).length() + 1))) {
                rule.getValue().forEach((k, v) -> put(values, k, v, parent));
            }
        }
        declarations(e.getAttribute("style")).forEach((k, v) -> put(values, k, v, parent));
        return new Style(values);
    }

    private static void put(Map<String, String> values, String key, String value, Style parent) {
        String v = value.trim();
        if (!v.equals("inherit")) {
            values.put(key, v);
        } else if (parent.values.containsKey(key)) {
            values.put(key, parent.values.get(key));
        }
    }

    private void element(Element e, AffineTransform at, Style parent, double alpha, int depth, boolean root) {
        if (++elements > MAX_ELEMENTS * 2 || depth > MAX_DEPTH) {
            throw new IllegalArgumentException("too much");
        }
        String name = name(e);
        Style style = style(e, parent);
        if (style.get("display", "").equals("none")) {
            return;
        }
        double here = alpha * share(style.get("opacity", "1"));
        AffineTransform to = new AffineTransform(at);
        to.concatenate(transform(e.getAttribute("transform")));
        switch (name) {
            case "svg", "g", "a", "switch" -> {
                if (name.equals("svg") && !root) {
                    to.translate(number(e, "x", 0), number(e, "y", 0));
                }
                children(e, to, style, here, depth);
            }
            case "symbol" -> {
                // (only through a <use>)
            }
            case "use" -> {
                String ref = e.hasAttribute("href") ? e.getAttribute("href") : e.getAttribute("xlink:href");
                Element target = ref.startsWith("#") ? byId.get(ref.substring(1)) : null;
                if (target != null) {
                    to.translate(number(e, "x", 0), number(e, "y", 0));
                    if (name(target).equals("symbol")) {
                        children(target, to, style(target, style), here, depth);
                    } else {
                        element(target, to, style, here, depth + 1, false);
                    }
                }
            }
            default -> {
                Shape shape = shape(e, name);
                if (shape != null && !style.get("visibility", "").equals("hidden")) {
                    paint(shape, !name.equals("line"), to, style, here);
                }
            }
        }
    }

    private void children(Element e, AffineTransform at, Style style, double alpha, int depth) {
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element child) {
                element(child, at, style, alpha, depth + 1, false);
            }
        }
    }

    private void paint(Shape shape, boolean fills, AffineTransform at, Style style, double alpha) {
        Integer fill = color(style.get("fill", "black"), style);
        if (fill != null && fills) {
            add(at.createTransformedShape(shape), style.get("fill-rule", "").equals("evenodd"), fill,
                    alpha * (fill >>> 24) / 255.0 * share(style.get("fill-opacity", "1")));
        }
        Integer stroke = color(style.get("stroke", "none"), style);
        double width = first(style.get("stroke-width", "1"), 1);
        if (stroke != null && width > 0) {
            int cap = switch (style.get("stroke-linecap", "")) {
                case "round" -> BasicStroke.CAP_ROUND;
                case "square" -> BasicStroke.CAP_SQUARE;
                default -> BasicStroke.CAP_BUTT;
            };
            int join = switch (style.get("stroke-linejoin", "")) {
                case "round" -> BasicStroke.JOIN_ROUND;
                case "bevel" -> BasicStroke.JOIN_BEVEL;
                default -> BasicStroke.JOIN_MITER;
            };
            Shape line = new BasicStroke((float) width, cap, join, (float) Math.max(1, first(style.get("stroke-miterlimit", "4"), 4)))
                    .createStrokedShape(shape);
            add(at.createTransformedShape(line), false, stroke, alpha * (stroke >>> 24) / 255.0 * share(style.get("stroke-opacity", "1")));
        }
    }

    private void add(Shape shape, boolean evenOdd, int rgb, double alpha) {
        if (alpha > 0.02) {
            painted.add(new Painted(shape, evenOdd, rgb & 0xFFFFFF, Math.min(1.0, alpha)));
        }
    }

    // ---- shapes ----

    @Nullable
    private static Shape shape(Element e, String name) {
        switch (name) {
            case "path" -> {
                return path(e.getAttribute("d"));
            }
            case "rect" -> {
                double w = number(e, "width", 0);
                double h = number(e, "height", 0);
                double rx = number(e, "rx", number(e, "ry", 0));
                double ry = number(e, "ry", rx);
                if (w <= 0 || h <= 0) {
                    return null;
                }
                return rx > 0 ? new RoundRectangle2D.Double(number(e, "x", 0), number(e, "y", 0), w, h, rx * 2, ry * 2)
                        : new Rectangle2D.Double(number(e, "x", 0), number(e, "y", 0), w, h);
            }
            case "circle" -> {
                double r = number(e, "r", 0);
                return r <= 0 ? null : new Ellipse2D.Double(number(e, "cx", 0) - r, number(e, "cy", 0) - r, r * 2, r * 2);
            }
            case "ellipse" -> {
                double rx = number(e, "rx", 0);
                double ry = number(e, "ry", 0);
                return rx <= 0 || ry <= 0 ? null : new Ellipse2D.Double(number(e, "cx", 0) - rx, number(e, "cy", 0) - ry, rx * 2, ry * 2);
            }
            case "line" -> {
                return new Line2D.Double(number(e, "x1", 0), number(e, "y1", 0), number(e, "x2", 0), number(e, "y2", 0));
            }
            case "polygon", "polyline" -> {
                List<Double> at = numbers(e.getAttribute("points"));
                if (at.size() < 4) {
                    return null;
                }
                Path2D.Double p = new Path2D.Double();
                p.moveTo(at.get(0), at.get(1));
                for (int i = 2; i + 1 < at.size(); i += 2) {
                    p.lineTo(at.get(i), at.get(i + 1));
                }
                if (name.equals("polygon")) {
                    p.closePath();
                }
                return p;
            }
            default -> {
                return null;
            }
        }
    }

    /** Reads a path's {@code d}; a mistake in it ends the path there, as browsers do. */
    private static Path2D.Double path(String d) {
        Path2D.Double p = new Path2D.Double();
        int[] i = {0};
        char command = 0;
        double x = 0;
        double y = 0;
        double startX = 0;
        double startY = 0;
        double lastX = 0; // the last curve's second handle, for S and T
        double lastY = 0;
        char last = 0;
        while (true) {
            separators(d, i);
            if (i[0] >= d.length()) {
                return p;
            }
            char c = d.charAt(i[0]);
            if (Character.isLetter(c)) {
                command = c;
                i[0]++;
            } else if (command == 0 || command == 'Z' || command == 'z') {
                return p;
            }
            boolean relative = Character.isLowerCase(command);
            char kind = Character.toUpperCase(command);
            if (kind != 'M' && p.getCurrentPoint() == null) {
                return p;
            }
            if (kind == 'Z') {
                p.closePath();
                x = startX;
                y = startY;
                p.moveTo(x, y);
                last = 'Z';
                continue;
            }
            int count = switch (kind) {
                case 'H', 'V' -> 1;
                case 'M', 'L', 'T' -> 2;
                case 'S', 'Q' -> 4;
                case 'C' -> 6;
                case 'A' -> 7;
                default -> 0;
            };
            double[] v = new double[count];
            for (int k = 0; k < count; k++) {
                separators(d, i);
                if (kind == 'A' && (k == 3 || k == 4)) { // (a flag: one digit, which may touch the next number)
                    if (i[0] >= d.length() || d.charAt(i[0]) != '0' && d.charAt(i[0]) != '1') {
                        return p;
                    }
                    v[k] = d.charAt(i[0]++) - '0';
                    continue;
                }
                Matcher m = NUMBER.matcher(d).region(i[0], d.length());
                if (!m.lookingAt()) {
                    return p;
                }
                v[k] = Double.parseDouble(m.group());
                i[0] = m.end();
            }
            if (count == 0) {
                return p;
            }
            if (relative && kind != 'H' && kind != 'V') {
                for (int k = kind == 'A' ? 5 : 0; k < count; k++) {
                    v[k] += (kind == 'A' ? k == 5 : k % 2 == 0) ? x : y;
                }
            }
            double fromX = x;
            double fromY = y;
            switch (kind) {
                case 'M' -> {
                    p.moveTo(v[0], v[1]);
                    startX = v[0];
                    startY = v[1];
                    command = relative ? 'l' : 'L'; // (more pairs are lines)
                }
                case 'L' -> p.lineTo(v[0], v[1]);
                case 'H' -> p.lineTo(relative ? x + v[0] : v[0], y);
                case 'V' -> p.lineTo(x, relative ? y + v[0] : v[0]);
                case 'C' -> p.curveTo(v[0], v[1], v[2], v[3], v[4], v[5]);
                case 'S' -> {
                    boolean smooth = last == 'C' || last == 'S';
                    p.curveTo(smooth ? 2 * x - lastX : x, smooth ? 2 * y - lastY : y, v[0], v[1], v[2], v[3]);
                }
                case 'Q' -> p.quadTo(v[0], v[1], v[2], v[3]);
                case 'T' -> {
                    boolean smooth = last == 'Q' || last == 'T';
                    lastX = smooth ? 2 * x - lastX : x;
                    lastY = smooth ? 2 * y - lastY : y;
                    p.quadTo(lastX, lastY, v[0], v[1]);
                }
                default -> arc(p, x, y, v);
            }
            x = p.getCurrentPoint().getX();
            y = p.getCurrentPoint().getY();
            switch (kind) {
                case 'C' -> {
                    lastX = v[2];
                    lastY = v[3];
                }
                case 'S', 'Q' -> {
                    lastX = v[0];
                    lastY = v[1];
                }
                case 'T' -> {
                    // (kept above)
                }
                default -> {
                    lastX = fromX;
                    lastY = fromY;
                }
            }
            last = kind;
        }
    }

    private static void separators(String d, int[] i) {
        while (i[0] < d.length() && (Character.isWhitespace(d.charAt(i[0])) || d.charAt(i[0]) == ',')) {
            i[0]++;
        }
    }

    /** The elliptical arc of a path, as curves (the SVG specification's appendix B.2.4). */
    private static void arc(Path2D.Double p, double x0, double y0, double[] v) {
        double rx = Math.abs(v[0]);
        double ry = Math.abs(v[1]);
        double x1 = v[5];
        double y1 = v[6];
        if (rx == 0 || ry == 0 || x0 == x1 && y0 == y1) {
            p.lineTo(x1, y1);
            return;
        }
        double turn = Math.toRadians(v[2]);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double dx = (x0 - x1) / 2;
        double dy = (y0 - y1) / 2;
        double px = cos * dx + sin * dy;
        double py = -sin * dx + cos * dy;
        double over = px * px / (rx * rx) + py * py / (ry * ry);
        if (over > 1) {
            rx *= Math.sqrt(over);
            ry *= Math.sqrt(over);
        }
        double a = rx * rx * ry * ry - rx * rx * py * py - ry * ry * px * px;
        double k = Math.sqrt(Math.max(0, a / (rx * rx * py * py + ry * ry * px * px))) * (v[3] == v[4] ? -1 : 1);
        double cxp = k * rx * py / ry;
        double cyp = -k * ry * px / rx;
        double cx = cos * cxp - sin * cyp + (x0 + x1) / 2;
        double cy = sin * cxp + cos * cyp + (y0 + y1) / 2;
        double from = Math.atan2((py - cyp) / ry, (px - cxp) / rx);
        double sweep = Math.atan2((-py - cyp) / ry, (-px - cxp) / rx) - from;
        if (v[4] == 0 && sweep > 0) {
            sweep -= 2 * Math.PI;
        } else if (v[4] != 0 && sweep < 0) {
            sweep += 2 * Math.PI;
        }
        int parts = Math.max(1, (int) Math.ceil(Math.abs(sweep) / (Math.PI / 2) - 1.0E-9));
        double step = sweep / parts;
        double t = 4.0 / 3.0 * Math.tan(step / 4);
        for (int n = 0; n < parts; n++) {
            double a0 = from + n * step;
            double a1 = a0 + step;
            double[] c = {Math.cos(a0) - t * Math.sin(a0), Math.sin(a0) + t * Math.cos(a0),
                    Math.cos(a1) + t * Math.sin(a1), Math.sin(a1) - t * Math.cos(a1), Math.cos(a1), Math.sin(a1)};
            double[] o = new double[6];
            for (int j = 0; j < 6; j += 2) {
                o[j] = cos * rx * c[j] - sin * ry * c[j + 1] + cx;
                o[j + 1] = sin * rx * c[j] + cos * ry * c[j + 1] + cy;
            }
            if (n == parts - 1) {
                o[4] = x1;
                o[5] = y1;
            }
            p.curveTo(o[0], o[1], o[2], o[3], o[4], o[5]);
        }
    }

    // ---- numbers, transforms, colours ----

    private static List<Double> numbers(String text) {
        List<Double> out = new ArrayList<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            out.add(Double.parseDouble(m.group()));
        }
        return out;
    }

    private static double first(String text, double otherwise) {
        Matcher m = NUMBER.matcher(text);
        return m.find() ? Double.parseDouble(m.group()) : otherwise;
    }

    private static double number(Element e, String key, double otherwise) {
        return e.hasAttribute(key) ? first(e.getAttribute(key), otherwise) : otherwise;
    }

    /** An opacity: a number or a percentage. */
    private static double share(String text) {
        double v = first(text, 1);
        return Math.max(0, Math.min(1, text.contains("%") ? v / 100 : v));
    }

    private static AffineTransform transform(String text) {
        AffineTransform out = new AffineTransform();
        Matcher m = CALL.matcher(text);
        while (m.find()) {
            List<Double> n = numbers(m.group(2));
            double a = n.isEmpty() ? 0 : n.get(0);
            double b = n.size() > 1 ? n.get(1) : 0;
            switch (m.group(1)) {
                case "matrix" -> {
                    if (n.size() == 6) {
                        out.concatenate(new AffineTransform(a, b, n.get(2), n.get(3), n.get(4), n.get(5)));
                    }
                }
                case "translate" -> out.translate(a, b);
                case "scale" -> out.scale(a, n.size() > 1 ? b : a);
                case "rotate" -> out.rotate(Math.toRadians(a), b, n.size() > 2 ? n.get(2) : 0);
                case "skewX" -> out.shear(Math.tan(Math.toRadians(a)), 0);
                case "skewY" -> out.shear(0, Math.tan(Math.toRadians(a)));
                default -> {
                }
            }
        }
        return out;
    }

    private static final Map<String, Integer> NAMES = new HashMap<>();

    static {
        String[] names = ("black 000000 white ffffff red ff0000 green 008000 blue 0000ff yellow ffff00 orange ffa500 purple 800080 "
                + "gray 808080 grey 808080 silver c0c0c0 gold ffd700 navy 000080 teal 008080 lime 00ff00 aqua 00ffff cyan 00ffff "
                + "magenta ff00ff fuchsia ff00ff maroon 800000 olive 808000 brown a52a2a pink ffc0cb crimson dc143c darkred 8b0000 "
                + "darkblue 00008b darkgreen 006400 darkgray a9a9a9 darkgrey a9a9a9 dimgray 696969 dimgrey 696969 lightgray d3d3d3 "
                + "lightgrey d3d3d3 lightblue add8e6 lightgreen 90ee90 skyblue 87ceeb deepskyblue 00bfff dodgerblue 1e90ff "
                + "royalblue 4169e1 steelblue 4682b4 midnightblue 191970 firebrick b22222 tomato ff6347 coral ff7f50 salmon fa8072 "
                + "darkorange ff8c00 goldenrod daa520 khaki f0e68c beige f5f5dc ivory fffff0 tan d2b48c chocolate d2691e "
                + "sienna a0522d indigo 4b0082 violet ee82ee plum dda0dd orchid da70d6 turquoise 40e0d0 limegreen 32cd32 "
                + "forestgreen 228b22 seagreen 2e8b57 springgreen 00ff7f slategray 708090 slategrey 708090 whitesmoke f5f5f5 "
                + "gainsboro dcdcdc hotpink ff69b4 deeppink ff1493 rebeccapurple 663399").split(" ");
        for (int i = 0; i + 1 < names.length; i += 2) {
            NAMES.put(names[i], 0xFF000000 | Integer.parseInt(names[i + 1], 16));
        }
    }

    /** A paint's colour (0xAARRGGBB), or null for none. */
    @Nullable
    private Integer color(String text, Style style) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (t.equals("none") || t.equals("transparent") || t.isEmpty()) {
            return null;
        }
        if (t.equals("currentcolor")) {
            String own = style.get("color", "black");
            return own.equalsIgnoreCase("currentcolor") ? Integer.valueOf(0xFF000000) : color(own, style);
        }
        if (t.startsWith("url(")) {
            int hash = text.indexOf('#');
            int end = text.indexOf(')');
            Element paint = hash < 0 || end < hash ? null : byId.get(text.substring(hash + 1, end).replaceAll("[\"']", "").trim());
            return paint == null ? null : middle(paint, 0);
        }
        if (t.startsWith("#")) {
            String hex = t.substring(1);
            if (!hex.matches("[0-9a-f]+")) {
                return 0xFF000000;
            }
            if (hex.length() == 3 || hex.length() == 4) {
                StringBuilder twice = new StringBuilder();
                for (char c : hex.toCharArray()) {
                    twice.append(c).append(c);
                }
                hex = twice.toString();
            }
            if (hex.length() == 8) {
                long v = Long.parseLong(hex, 16);
                return (int) (v >> 8 | v << 24);
            }
            return hex.length() == 6 ? 0xFF000000 | Integer.parseInt(hex, 16) : 0xFF000000;
        }
        if (t.startsWith("rgb")) {
            List<Double> n = numbers(t);
            if (n.size() < 3) {
                return 0xFF000000;
            }
            double k = t.contains("%") ? 2.55 : 1;
            int a = n.size() > 3 ? (int) Math.round(Math.max(0, Math.min(1, n.get(3))) * 255) : 255;
            return a << 24 | part(n.get(0) * k) << 16 | part(n.get(1) * k) << 8 | part(n.get(2) * k);
        }
        return NAMES.getOrDefault(t, 0xFF000000);
    }

    private static int part(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    /** The mean colour of a gradient's stops (its own, or those of the one it refers to). */
    @Nullable
    private Integer middle(Element gradient, int depth) {
        double[] sum = new double[4];
        int n = 0;
        for (Node node = gradient.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element stop && name(stop).equals("stop")) {
                Style style = style(stop, new Style(Map.of()));
                Integer c = color(style.get("stop-color", "black"), style);
                if (c != null) {
                    sum[0] += c >> 16 & 255;
                    sum[1] += c >> 8 & 255;
                    sum[2] += c & 255;
                    sum[3] += (c >>> 24) * share(style.get("stop-opacity", "1"));
                    n++;
                }
            }
        }
        if (n > 0) {
            return part(sum[3] / n) << 24 | part(sum[0] / n) << 16 | part(sum[1] / n) << 8 | part(sum[2] / n);
        }
        String ref = gradient.hasAttribute("href") ? gradient.getAttribute("href") : gradient.getAttribute("xlink:href");
        Element other = ref.startsWith("#") && depth < 8 ? byId.get(ref.substring(1)) : null;
        return other == null ? null : middle(other, depth + 1);
    }

    // ---- pixels ----

    @Nullable
    private PixelPicture.Raw pixels(int side, boolean sharp) {
        try {
            return drawn(side, sharp);
        } catch (RuntimeException e) {
            return null; // (not a sound drawing)
        }
    }

    @Nullable
    private PixelPicture.Raw drawn(int side, boolean sharp) {
        int k = sharp ? FINE_SHARP : FINE;
        Rectangle2D all = null;
        for (Painted one : painted) {
            Rectangle2D b = one.shape.getBounds2D();
            if (Double.isFinite(b.getWidth() + b.getHeight() + b.getX() + b.getY()) && b.getWidth() + b.getHeight() > 0) {
                all = all == null ? b : all.createUnion(b);
            }
        }
        if (all == null || Math.max(all.getWidth(), all.getHeight()) <= 0) {
            return null;
        }
        double scale = side * k / Math.max(all.getWidth(), all.getHeight());
        int w = Math.max(1, Math.min(side, (int) Math.ceil(all.getWidth() * scale / k - 0.05)));
        int h = Math.max(1, Math.min(side, (int) Math.ceil(all.getHeight() * scale / k - 0.05)));
        int fw = w * k;
        int fh = h * k;
        // (in the middle of its pixels)
        AffineTransform to = AffineTransform.getTranslateInstance((fw - all.getWidth() * scale) / 2, (fh - all.getHeight() * scale) / 2);
        to.scale(scale, scale);
        to.translate(-all.getX(), -all.getY());
        int[] fine = new int[fw * fh];
        for (Painted one : painted) {
            fill(one, to, fine, fw, fh);
        }
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out[y * w + x] = sharp ? PixelPicture.mean(fine, fw, x * k, y * k, (x + 1) * k, (y + 1) * k) : most(fine, fw, x * k, y * k);
            }
        }
        return new PixelPicture.Raw(w, h, out);
    }

    private static void fill(Painted one, AffineTransform to, int[] fine, int w, int h) {
        List<double[]> edges = new ArrayList<>();
        PathIterator it = new FlatteningPathIterator(one.shape.getPathIterator(to), 0.2, 8);
        double[] c = new double[6];
        double x = 0;
        double y = 0;
        double sx = 0;
        double sy = 0;
        for (; !it.isDone(); it.next()) {
            int kind = it.currentSegment(c);
            if (kind == PathIterator.SEG_LINETO) {
                edge(edges, x, y, c[0], c[1]);
                x = c[0];
                y = c[1];
            } else {
                edge(edges, x, y, sx, sy); // (a fill closes every part)
                if (kind == PathIterator.SEG_MOVETO) {
                    sx = c[0];
                    sy = c[1];
                }
                x = sx;
                y = sy;
            }
        }
        edge(edges, x, y, sx, sy);
        edges.sort(java.util.Comparator.comparingDouble(e -> Math.min(e[1], e[3])));
        List<double[]> live = new ArrayList<>();
        int next = 0;
        for (int row = 0; row < h; row++) {
            double at = row + 0.5;
            while (next < edges.size() && Math.min(edges.get(next)[1], edges.get(next)[3]) <= at) {
                live.add(edges.get(next++));
            }
            live.removeIf(e -> Math.max(e[1], e[3]) <= at);
            if (live.isEmpty()) {
                continue;
            }
            double[][] hits = new double[live.size()][];
            for (int i = 0; i < hits.length; i++) {
                double[] e = live.get(i);
                hits[i] = new double[] {e[0] + (at - e[1]) * (e[2] - e[0]) / (e[3] - e[1]), e[3] > e[1] ? 1 : -1};
            }
            Arrays.sort(hits, java.util.Comparator.comparingDouble(a -> a[0]));
            int wound = 0;
            for (int i = 0; i + 1 < hits.length; i++) {
                wound += (int) hits[i][1];
                if (one.evenOdd ? i % 2 == 0 : wound != 0) {
                    int from = (int) Math.max(0, Math.ceil(hits[i][0] - 0.5));
                    int end = (int) Math.min(w, Math.ceil(hits[i + 1][0] - 0.5));
                    for (int px = from; px < end; px++) {
                        fine[row * w + px] = over(fine[row * w + px], one.rgb, one.alpha);
                    }
                }
            }
        }
    }

    private static void edge(List<double[]> edges, double x0, double y0, double x1, double y1) {
        if (y0 != y1 && Double.isFinite(x0 + y0 + x1 + y1)) {
            edges.add(new double[] {x0, y0, x1, y1});
        }
    }

    private static int over(int under, int rgb, double alpha) {
        if (alpha >= 0.999) {
            return 0xFF000000 | rgb;
        }
        double below = (under >>> 24) / 255.0 * (1 - alpha);
        double all = alpha + below;
        int out = part(all * 255) << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= part(((rgb >> shift & 255) * alpha + (under >> shift & 255) * below) / all) << shift;
        }
        return out;
    }

    /** The colour most of a pixel has, or 0 when too little of it is covered. */
    private static int most(int[] fine, int w, int x0, int y0) {
        Map<Integer, Integer> counts = new HashMap<>();
        int covered = 0;
        for (int y = y0; y < y0 + FINE; y++) {
            for (int x = x0; x < x0 + FINE; x++) {
                int c = fine[y * w + x];
                if (c >>> 24 >= 90) {
                    covered++;
                    counts.merge(c & 0xFFFFFF, 1, Integer::sum);
                }
            }
        }
        if (covered < COVERED * FINE * FINE) {
            return 0;
        }
        int best = 0;
        int most = 0;
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            if (e.getValue() > most || e.getValue() == most && e.getKey() < best) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        return 0xFF000000 | best;
    }
}
