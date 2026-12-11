package com.app.meridian.media.services;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.stereotype.Component;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.media.UploadProperties;

/**
 * The Java stand-in for the {@code sharp} call this replaces: downscale to
 * {@code meridian.uploads.max-width} and re-encode small, without adding an image library.
 *
 * <p>JPEG is written with an explicit quality through {@link ImageWriteParam}; PNG is kept when the
 * source has transparency (a school crest usually does), JPEG otherwise. Upscaling is never done.
 */
@Component
public class ImageCompressor {

    private final UploadProperties properties;

    public ImageCompressor(UploadProperties properties) {
        this.properties = properties;
    }

    public Compressed compress(byte[] raw) {
        requireReasonableSize(raw);
        BufferedImage source = read(raw);
        boolean alpha = source.getColorModel().hasAlpha();
        BufferedImage prepared = resize(source);
        byte[] encoded = alpha ? writePng(prepared) : writeJpeg(prepared);
        return new Compressed(encoded, alpha ? "png" : "jpg", prepared.getWidth(),
                prepared.getHeight());
    }

    /** A 5 MB PNG can declare 30,000 x 30,000 pixels; decoding that would exhaust the heap. */
    private static final long MAX_PIXELS = 40_000_000L;

    private void requireReasonableSize(byte[] raw) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(raw))) {
            Iterator<javax.imageio.ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return; // read() produces the "not an image" error
            }
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > MAX_PIXELS) {
                    throw new BadRequestException("That image is too large — use one under 40 megapixels");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new BadRequestException("That image could not be read");
        }
    }

    private BufferedImage read(byte[] raw) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(raw));
            if (image == null) {
                throw new BadRequestException(
                        "That file is not an image the server can read — send a JPG or PNG");
            }
            return image;
        } catch (IOException ex) {
            throw new BadRequestException("That image could not be read");
        }
    }

    private BufferedImage resize(BufferedImage source) {
        int maxWidth = Math.max(1, properties.maxWidth());
        if (source.getWidth() <= maxWidth) {
            // keep the alpha channel: compress() writes a PNG for these, and flattening here used to
            // turn a small transparent crest white. writeJpeg flattens on its own when it has to.
            return source;
        }
        int width = maxWidth;
        int height = Math.max(1, Math.round(source.getHeight() * (maxWidth / (float) source.getWidth())));
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return scaled;
    }

    /** JPEG has no alpha channel: flatten onto white so a transparent PNG does not turn black. */
    private BufferedImage toRgb(BufferedImage source) {
        if (!source.getColorModel().hasAlpha()) {
            return source;
        }
        BufferedImage flat = new BufferedImage(source.getWidth(), source.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = flat.createGraphics();
        try {
            graphics.setColor(java.awt.Color.WHITE);
            graphics.fillRect(0, 0, source.getWidth(), source.getHeight());
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return flat;
    }

    private byte[] writeJpeg(BufferedImage image) {
        BufferedImage rgb = image.getColorModel().hasAlpha() ? toRgb(image) : image;
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new BadRequestException("This server cannot encode JPEG images");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality((float) Math.min(1.0, Math.max(0.1, properties.jpegQuality())));
            }
            writer.write(null, new IIOImage(rgb, null, null), param);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("That image could not be compressed");
        } finally {
            writer.dispose();
        }
    }

    private byte[] writePng(BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("That image could not be compressed");
        }
    }

    /**
     * @param bytes  the compressed file
     * @param format {@code jpg} or {@code png}
     */
    public record Compressed(byte[] bytes, String format, int width, int height) {
    }
}
