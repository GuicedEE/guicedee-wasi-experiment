package com.guicedee.wasi.render;

import com.jwebmp.core.base.servlets.enumarations.ComponentTypes;
import com.jwebmp.core.services.DefaultRenderer;
import com.jwebmp.core.services.IPage;
import com.jwebmp.plugins.bootstrap.badge.BSBadgeOptions;
import com.jwebmp.plugins.bootstrap.toggle.BSToggleAttributes;

/** Page fragment renderer shared by Maven/JVM, standalone WASI and browser Wasm. */
public final class BadgeRenderer implements DefaultRenderer<BadgeRenderer> {
    private final String label;
    private final boolean bootstrap5;

    private BadgeRenderer(String label, boolean bootstrap5) {
        this.label = label;
        this.bootstrap5 = bootstrap5;
    }

    @Override public StringBuilder render(IPage<?> page) {
        if (label == null || label.length() > 64) throw new IllegalArgumentException("Invalid badge label");
        var html = new StringBuilder();
        if (label.isEmpty()) return html;
        var span = ComponentTypes.Span.getComponentTag();
        var button = ComponentTypes.Button.getComponentTag();
        var div = ComponentTypes.Div.getComponentTag();
        String toggle = BSToggleAttributes.Data_Toggle.toString();
        String target = BSToggleAttributes.Data_Target.toString();
        String color = BSBadgeOptions.Badge_Primary.toString();
        String pill = BSBadgeOptions.Badge_Pill.toString();
        if (bootstrap5) {
            toggle = "data-bs-toggle";
            target = "data-bs-target";
            color = "text-bg-primary";
            pill = "rounded-pill";
        }
        html.append("<").append(span).append(" class=\"").append(BSBadgeOptions.Badge).append(" ")
                .append(color).append(" ").append(pill).append("\">")
                .append(label.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
                .append("</").append(span).append(">");
        html.append("<").append(button).append(" type=\"button\" ").append(toggle).append("=\"collapse\" ")
                .append(target).append("=\"#detail\" aria-controls=\"detail\" aria-expanded=\"false\">Details</")
                .append(button).append("><").append(div).append(" class=\"collapse\" id=\"detail\">Detail</")
                .append(div).append(">");
        return html;
    }

    public static String fragment(String label, boolean bootstrap5) {
        try { return new BadgeRenderer(label, bootstrap5).render(null).toString(); }
        catch (IllegalArgumentException invalid) { return "invalid badge"; }
    }

    public static void main(String[] args) {
        for (String label : new String[]{"Item", "Tea & <leaf>", "", null}) {
            System.out.println(fragment(label, true));
        }
        System.out.println(fragment("Item", false));
    }
}
