package dev.lesteoff.celestialskilltree.graph;

public record TreeImage(
        String id,
        String texture,
        String text,
        Vec2 position,
        double width,
        double height,
        double rotation,
        String align) {
    public TreeImage {
        texture = texture == null ? "" : texture;
        text = text == null ? "" : text;
        align = align == null || align.isEmpty() ? "center" : align;
    }

    public boolean hasTexture() {
        return !texture.isEmpty();
    }

    public boolean hasText() {
        return !text.isEmpty();
    }
}
