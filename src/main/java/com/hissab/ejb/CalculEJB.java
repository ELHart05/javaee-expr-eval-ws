package com.hissab.ejb;

import javax.ejb.Stateless;
import java.util.*;
import java.util.List;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

// For OCR functionality
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.awt.*;

@Stateless
public class CalculEJB implements CalculEJBLocal {

    private static final Logger LOGGER = Logger.getLogger(CalculEJB.class.getName());

    @Override
    public double calculerExpression(String expression) throws Exception {
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression is empty");
        }
        if (!validerExpression(expression)) {
            throw new Exception("Invalid expression");
        }
        try {
            return evaluateExpression(expression.trim());
        } catch (Exception e) {
            throw new Exception("Calculation error: " + e.getMessage(), e);
        }
    }
    
    @Override
    public String extractExpressionFromImage(byte[] imageData) throws Exception {
        if (imageData == null || imageData.length == 0) {
            throw new IllegalArgumentException("Image data is empty");
        }

        String extractedExpression = performOCR(imageData);
        if (extractedExpression == null || extractedExpression.trim().isEmpty()) {
            throw new Exception("OCR failed to extract any expression from the image.");
        }

        LOGGER.info("OCR extracted expression: " + extractedExpression);

        if (!validerExpression(extractedExpression)) {
            throw new Exception("Extracted expression is not valid: " + extractedExpression);
        }

        return extractedExpression;
    }

    @Override
    public double calculerExpressionImage(byte[] imageData) throws Exception {
        if (imageData == null || imageData.length == 0) {
            throw new IllegalArgumentException("Image data is empty");
        }
        String extractedExpression = extractExpressionFromImage(imageData);
        return calculerExpression(extractedExpression);
    }

    @Override
    public boolean validerExpression(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            LOGGER.warning("Validation failed: expression is null or empty");
            return false;
        }
        try {
            String cleanExpr = expression.trim();
            // Basic character validation - allow spaces, digits, operators, parentheses, letters, dots
            if (!cleanExpr.matches("^[0-9+\\-*/().a-zA-Z\\s]+$")) {
                LOGGER.warning("Validation failed: invalid characters in '" + cleanExpr + "'");
                return false;
            }
            if (!hasBalancedParentheses(cleanExpr)) {
                LOGGER.warning("Validation failed: unbalanced parentheses in '" + cleanExpr + "'");
                return false;
            }
            if (hasInvalidPatterns(cleanExpr)) {
                LOGGER.warning("Validation failed: invalid patterns in '" + cleanExpr + "'");
                return false;
            }
            double result = evaluateExpression(cleanExpr);
            boolean isValid = !Double.isNaN(result) && !Double.isInfinite(result);
            if (!isValid) {
                LOGGER.warning("Validation failed: result is NaN or Infinite for '" + cleanExpr + "'");
            }
            return isValid;
        } catch (Exception e) {
            LOGGER.warning("Validation failed for '" + expression + "': " + e.getMessage());
            return false;
        }
    }

    /**
     * Performs OCR on the given image bytes using Tesseract.
     * Reads tessdata path from the TESSDATA_PREFIX environment variable,
     * falling back to the system default if not set.
     */
    private String performOCR(byte[] imageData) throws Exception {
        LOGGER.info("Starting OCR process, image size: " + imageData.length + " bytes");
        Path tempImageFile = null;
        Path processedImageFile = null;
        try {
            tempImageFile = Files.createTempFile("ocr_image_", ".png");
            Files.write(tempImageFile, imageData);

            BufferedImage originalImage = ImageIO.read(tempImageFile.toFile());
            if (originalImage == null) {
                throw new Exception("Unable to read image data - invalid image format");
            }
            LOGGER.info("Image loaded: " + originalImage.getWidth() + "x" + originalImage.getHeight() + " pixels");

            BufferedImage processedImage = preprocessImage(originalImage);
            processedImageFile = Files.createTempFile("ocr_processed_", ".png");
            ImageIO.write(processedImage, "png", processedImageFile.toFile());

            Tesseract tesseract = createTesseractInstance();
            String rawText = tesseract.doOCR(processedImageFile.toFile());
            LOGGER.info("Raw OCR output: '" + rawText + "'");

            String cleanExpression = cleanOCRResult(rawText);
            LOGGER.info("Cleaned OCR expression: '" + cleanExpression + "'");
            return cleanExpression;
        } catch (TesseractException e) {
            LOGGER.severe("Tesseract OCR error: " + e.getMessage());
            throw new Exception("OCR processing failed: " + e.getMessage(), e);
        } catch (IOException e) {
            LOGGER.severe("Image processing error: " + e.getMessage());
            throw new Exception("Image processing failed: " + e.getMessage(), e);
        } finally {
            // Clean up temporary files
            if (tempImageFile != null) {
                try { Files.deleteIfExists(tempImageFile); } catch (IOException ignored) {}
            }
            if (processedImageFile != null) {
                try { Files.deleteIfExists(processedImageFile); } catch (IOException ignored) {}
            }
        }
    }

    /**
     * Creates a Tesseract instance. Reads tessdata path from the TESSDATA_PREFIX
     * environment variable. If not set, Tesseract uses its system default.
     */
    private Tesseract createTesseractInstance() throws Exception {
        LOGGER.info("Initializing Tesseract OCR...");
        Tesseract tesseract = new Tesseract();
        try {
            String tessdataPath = System.getenv("TESSDATA_PREFIX");
            if (tessdataPath != null && !tessdataPath.isEmpty()) {
                tesseract.setDatapath(tessdataPath);
                LOGGER.info("Using TESSDATA_PREFIX: " + tessdataPath);
            } else {
                LOGGER.warning("TESSDATA_PREFIX not set; using Tesseract system default path");
            }
            tesseract.setLanguage("eng");
            tesseract.setPageSegMode(8); // Single word - better for math expressions
            tesseract.setOcrEngineMode(1); // Neural nets LSTM engine only
            List<String> configs = Arrays.asList(
                "-c", "tessedit_char_whitelist=0123456789+-*/.()sincoatlgexpqr ",
                "-c", "classify_bln_numeric_mode=1"
            );
            tesseract.setConfigs(configs);
            LOGGER.info("Tesseract initialized successfully");
            return tesseract;
        } catch (Exception e) {
            LOGGER.severe("Failed to initialize Tesseract: " + e.getMessage());
            // Fallback: minimal configuration
            try {
                Tesseract fallback = new Tesseract();
                fallback.setLanguage("eng");
                LOGGER.warning("Using fallback Tesseract initialization");
                return fallback;
            } catch (Exception fallbackError) {
                throw new Exception("Unable to initialize Tesseract OCR: " + e.getMessage() +
                        ". Fallback also failed: " + fallbackError.getMessage(), e);
            }
        }
    }

    /**
     * Simple image preprocessing: converts to grayscale and upscales if too small.
     */
    private BufferedImage preprocessImage(BufferedImage originalImage) {
        int width = originalImage.getWidth();
        int height = originalImage.getHeight();
        // Scale up if image is too small (less than 300px wide)
        BufferedImage workingImage = originalImage;
        if (width < 300) {
            int newWidth = 300;
            int newHeight = (int) ((double) newWidth / width * height);
            BufferedImage scaledImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = scaledImage.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.drawImage(originalImage, 0, 0, newWidth, newHeight, null);
            g2d.dispose();
            workingImage = scaledImage;
            LOGGER.fine("Image scaled to: " + newWidth + "x" + newHeight);
        }
        // Convert to grayscale
        BufferedImage grayImage = new BufferedImage(
            workingImage.getWidth(),
            workingImage.getHeight(),
            BufferedImage.TYPE_BYTE_GRAY
        );
        Graphics2D g2d = grayImage.createGraphics();
        g2d.drawImage(workingImage, 0, 0, null);
        g2d.dispose();
        LOGGER.fine("Image converted to grayscale");
        return grayImage;
    }

    /**
     * Cleans OCR result and fixes common recognition errors.
     */
    private String cleanOCRResult(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return "";
        }
        // Remove extra whitespace and newlines
        String cleaned = rawText.trim().replaceAll("\\s+", " ");
        // Remove spaces around operators and parentheses
        cleaned = cleaned.replaceAll("\\s*([+\\-*/()=])\\s*", "$1");
        // Common OCR symbol corrections
        cleaned = cleaned.replace("×", "*")
                .replace("÷", "/")
                .replace("—", "-")
                .replace("–", "-")
                .replace(",", ".")
                .replace("x", "*")  // lowercase x often means multiplication
                .replace("X", "*"); // uppercase X often means multiplication
        // Common character corrections (only most obvious ones)
        cleaned = cleaned.replace("O", "0")   // O to 0
                .replace("I", "1")    // I to 1
                .replace("l", "1")    // l to 1
                .replace("S", "5");   // S to 5 (sometimes)
        // Fix function names (basic ones)
        cleaned = cleaned.toLowerCase()
                .replace("5in", "sin")
                .replace("c05", "cos")
                .replace("1n", "ln");
        // Remove any characters that aren't mathematical
        cleaned = cleaned.replaceAll("[^0-9+\\-*/.()sincoatlgexpqr]", "");
        // Remove any double operators
        cleaned = cleaned.replaceAll("([+\\-*/])\\1+", "$1");
        // Final cleanup - remove any remaining spaces
        cleaned = cleaned.replaceAll("\\s", "");
        LOGGER.fine("Cleaned OCR result: '" + cleaned + "'");
        return cleaned;
    }

    private boolean hasBalancedParentheses(String expression) {
        int count = 0;
        for (char c : expression.toCharArray()) {
            if (c == '(') {
                count++;
            } else if (c == ')') {
                count--;
                if (count < 0) {
                    return false; // More closing than opening
                }
            }
        }
        return count == 0; // Equal number of opening and closing
    }

    private boolean hasInvalidPatterns(String expression) {
        String expr = expression.replaceAll("\\s+", "");
        // Check for consecutive operators (except unary minus)
        if (expr.matches(".*[+*/]{2,}.*")) {
            return true;
        }
        // Check for expressions starting/ending with binary operators
        if (expr.matches("^[+*/].*") || expr.matches(".*[+*/]$")) {
            return true;
        }
        // Check for empty parentheses
        if (expr.contains("()")) {
            return true;
        }
        return false;
    }

    private double evaluateExpression(String expression) throws Exception {
        ExpressionEvaluator evaluator = new ExpressionEvaluator();
        return evaluator.evaluate(expression);
    }

    // Inner class for expression evaluation
    private static class ExpressionEvaluator {
        private String expr;
        private int pos;

        double evaluate(String expression) throws Exception {
            if (expression == null || expression.trim().isEmpty()) {
                throw new Exception("Expression is empty");
            }
            this.expr = expression.replaceAll("\\s+", "");
            this.pos = 0;
            if (this.expr.isEmpty()) {
                throw new Exception("Expression is empty after cleanup");
            }
            System.out.println("DEBUG: Evaluating expression: '" + this.expr + "'");
            double result = parseExpression();
            // Check if we've consumed the entire expression
            if (pos < expr.length()) {
                throw new Exception("Invalid expression: unexpected characters at position " + pos);
            }
            System.out.println("DEBUG: Expression evaluated successfully: " + result);
            return result;
        }

        private char peek() {
            return pos < expr.length() ? expr.charAt(pos) : '\0';
        }

        private char next() {
            return pos < expr.length() ? expr.charAt(pos++) : '\0';
        }

        private double parseExpression() throws Exception {
            double result = parseTerm();
            while (pos < expr.length()) {
                char op = peek();
                if (op == '+') {
                    pos++; // consume '+'
                    result += parseTerm();
                } else if (op == '-') {
                    pos++; // consume '-'
                    result -= parseTerm();
                } else {
                    break;
                }
            }
            return result;
        }

        private double parseTerm() throws Exception {
            double result = parseFactor();
            while (pos < expr.length()) {
                char op = peek();
                if (op == '*') {
                    pos++; // consume '*'
                    result *= parseFactor();
                } else if (op == '/') {
                    pos++; // consume '/'
                    double divisor = parseFactor();
                    if (Math.abs(divisor) < 1e-10) {
                        throw new Exception("Division par zéro");
                    }
                    result /= divisor;
                } else {
                    break;
                }
            }
            return result;
        }

        private double parseFactor() throws Exception {
            if (pos >= expr.length()) {
                throw new Exception("Incomplete expression");
            }
            char ch = peek();
            // Handle unary operators
            if (ch == '+') {
                pos++;
                return parseFactor();
            } else if (ch == '-') {
                pos++;
                return -parseFactor();
            }
            // Handle parentheses
            if (ch == '(') {
                pos++; // consume '('
                double result = parseExpression();
                if (pos >= expr.length() || peek() != ')') {
                    throw new Exception("Missing closing parenthesis");
                }
                pos++; // consume ')'
                // Handle exponentiation after parentheses
                if (pos < expr.length() && peek() == '^') {
                    pos++; // consume '^'
                    result = Math.pow(result, parseFactor());
                }
                return result;
            }
            // Handle numbers
            if (Character.isDigit(ch) || ch == '.') {
                return parseNumber();
            }
            // Handle functions and constants
            if (Character.isLetter(ch)) {
                return parseFunction();
            }
            throw new Exception("Unexpected character: " + ch + " at position " + pos);
        }

        private double parseNumber() throws Exception {
            int start = pos;
            boolean hasDot = false;
            while (pos < expr.length()) {
                char ch = expr.charAt(pos);
                if (Character.isDigit(ch)) {
                    pos++;
                } else if (ch == '.' && !hasDot) {
                    hasDot = true;
                    pos++;
                } else {
                    break;
                }
            }
            if (start == pos) {
                throw new Exception("Number expected at position " + pos);
            }
            String numberStr = expr.substring(start, pos);
            if (numberStr.equals(".")) {
                throw new Exception("Invalid number: " + numberStr);
            }
            try {
                double result = Double.parseDouble(numberStr);
                // Handle exponentiation after number
                if (pos < expr.length() && peek() == '^') {
                    pos++; // consume '^'
                    result = Math.pow(result, parseFactor());
                }
                return result;
            } catch (NumberFormatException e) {
                throw new Exception("Invalid number: " + numberStr);
            }
        }

        private double parseFunction() throws Exception {
            int start = pos;
            while (pos < expr.length() && Character.isLetter(expr.charAt(pos))) {
                pos++;
            }
            String name = expr.substring(start, pos).toLowerCase();
            // Handle constants
            if (name.equals("pi")) {
                double result = Math.PI;
                if (pos < expr.length() && peek() == '^') {
                    pos++; // consume '^'
                    result = Math.pow(result, parseFactor());
                }
                return result;
            } else if (name.equals("e")) {
                double result = Math.E;
                if (pos < expr.length() && peek() == '^') {
                    pos++; // consume '^'
                    result = Math.pow(result, parseFactor());
                }
                return result;
            }
            // Handle functions
            if (pos >= expr.length() || peek() != '(') {
                throw new Exception("Unknown function or missing opening parenthesis: " + name);
            }
            pos++; // consume '('
            double arg = parseExpression();
            if (pos >= expr.length() || peek() != ')') {
                throw new Exception("Missing closing parenthesis for " + name);
            }
            pos++; // consume ')'
            double result = applyFunction(name, arg);
            // Handle exponentiation after function
            if (pos < expr.length() && peek() == '^') {
                pos++; // consume '^'
                result = Math.pow(result, parseFactor());
            }
            return result;
        }

        private double applyFunction(String func, double arg) throws Exception {
            switch (func) {
                case "sin": return Math.sin(arg);
                case "cos": return Math.cos(arg);
                case "tan": return Math.tan(arg);
                case "asin":
                    if (arg < -1 || arg > 1) throw new Exception("asin: argument out of domain [-1,1]");
                    return Math.asin(arg);
                case "acos":
                    if (arg < -1 || arg > 1) throw new Exception("acos: argument out of domain [-1,1]");
                    return Math.acos(arg);
                case "atan": return Math.atan(arg);
                case "log":
                    if (arg <= 0) throw new Exception("log: argument must be positive");
                    return Math.log10(arg);
                case "ln":
                    if (arg <= 0) throw new Exception("ln: argument must be positive");
                    return Math.log(arg);
                case "exp": return Math.exp(arg);
                case "sqrt":
                    if (arg < 0) throw new Exception("sqrt: argument cannot be negative");
                    return Math.sqrt(arg);
                case "abs": return Math.abs(arg);
                case "ceil": return Math.ceil(arg);
                case "floor": return Math.floor(arg);
                case "round": return Math.round(arg);
                default: throw new Exception("Unsupported function: " + func);
            }
        }
    }
}
