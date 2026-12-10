package pers.yufiria.craftorithm.item;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class NamespacedItemIdStack {

    private @NotNull NamespacedItemId itemId;
    private int amount;

    public NamespacedItemIdStack(@NotNull NamespacedItemId itemId) {
        this.itemId = itemId;
        this.amount = 1;
    }

    public NamespacedItemIdStack(@NotNull NamespacedItemId itemId, int amount) {
        this.itemId = itemId;
        this.amount = amount;
    }

    public NamespacedItemIdStack(@NotNull NamespacedItemId itemId, @NotNull Integer amount) {
        this.itemId = itemId;
        this.amount = amount;
    }

    public @NotNull NamespacedItemId itemId() {
        return itemId;
    }

    public NamespacedItemIdStack setItemId(NamespacedItemId itemId) {
        this.itemId = itemId;
        return this;
    }

    public @NotNull Integer amount() {
        return amount;
    }

    public int rawAmount() {
        return amount;
    }

    public NamespacedItemIdStack setAmount(int amount) {
        this.amount = amount;
        return this;
    }

    public NamespacedItemIdStack setAmount(Integer amount) {
        this.amount = amount;
        return this;
    }

    @Override
    public final boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof NamespacedItemIdStack that)) return false;

        return this.amount == that.amount && itemId.equals(that.itemId);
    }

    public boolean isSimilar(NamespacedItemIdStack that) {
        if (this == that) return true;
        if (that == null) {
            return false;
        }
        return this.itemId.equals(that.itemId);
    }

    @Override
    public int hashCode() {
        int result = itemId.hashCode();
        result = 31 * result + amount;
        return result;
    }

    @Override
    public String toString() {
        return amount <= 1 ? itemId.toString() : itemId + " " + amount;
    }

    @Nullable
    public static NamespacedItemIdStack fromString(String string) {
        if (string == null || string.isEmpty()) return null;
        int lastSpaceIndex = string.lastIndexOf(' ');
        if (lastSpaceIndex == -1) {
            NamespacedItemId itemId = NamespacedItemId.fromString(string);
            return itemId != null ? new NamespacedItemIdStack(itemId) : null;
        }
        String amountStr = string.substring(lastSpaceIndex + 1).trim();
        Integer parsedAmount = tryParseInt(amountStr);
        if (parsedAmount != null) {
            NamespacedItemId itemId = NamespacedItemId.fromString(string.substring(0, lastSpaceIndex));
            return itemId != null ? new NamespacedItemIdStack(itemId, parsedAmount.intValue()) : null;
        }
        NamespacedItemId itemId = NamespacedItemId.fromString(string);
        return itemId != null ? new NamespacedItemIdStack(itemId, 1) : null;
    }

    private static @Nullable Integer tryParseInt(String text) {
        int len = text.length();
        if (len == 0) {
            return null;
        }
        int start = (text.charAt(0) == '-' || text.charAt(0) == '+') ? 1 : 0;
        if (start == len) {
            return null;
        }
        for (int i = start; i < len; i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

}