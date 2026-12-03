package com.imzako.wuwa.gateway;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ProtoWire {

    private ProtoWire() {
    }

    static byte[] bytes(byte[] message, int wantedField) {
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (field == wantedField && wireType == 2) {
                return cursor.lengthDelimited();
            }
            cursor.skip(wireType);
        }
        return new byte[0];
    }

    static List<byte[]> messages(byte[] message, int wantedField) {
        List<byte[]> values = new ArrayList<>();
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (field == wantedField && wireType == 2) {
                values.add(cursor.lengthDelimited());
            } else {
                cursor.skip(wireType);
            }
        }
        return List.copyOf(values);
    }

    static String string(byte[] message, int field) {
        return new String(bytes(message, field), StandardCharsets.UTF_8);
    }

    static long integer(byte[] message, int wantedField) {
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (field == wantedField && wireType == 0) {
                return cursor.varint();
            }
            cursor.skip(wireType);
        }
        return 0;
    }

    static List<Long> integers(byte[] message, int wantedField) {
        List<Long> values = new ArrayList<>();
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (field != wantedField) {
                cursor.skip(wireType);
            } else if (wireType == 0) {
                values.add(cursor.varint());
            } else if (wireType == 2) {
                Cursor packed = new Cursor(cursor.lengthDelimited());
                while (packed.hasRemaining()) {
                    values.add(packed.varint());
                }
            } else {
                cursor.skip(wireType);
            }
        }
        return List.copyOf(values);
    }

    static float float32(byte[] message, int wantedField) {
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (field == wantedField && wireType == 5) {
                return Float.intBitsToFloat(cursor.fixed32());
            }
            cursor.skip(wireType);
        }
        return 0;
    }

    static LengthDelimitedField firstMessageInRange(byte[] message, int firstField, int lastField) {
        Cursor cursor = new Cursor(message);
        while (cursor.hasRemaining()) {
            long tag = cursor.varint();
            int field = (int) (tag >>> 3);
            int wireType = (int) (tag & 7);
            if (wireType == 2 && field >= firstField && field <= lastField) {
                return new LengthDelimitedField(field, cursor.lengthDelimited());
            }
            cursor.skip(wireType);
        }
        return null;
    }

    static Writer writer() {
        return new Writer();
    }

    static final class Writer {

        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        Writer integer(int field, long value) {
            if (value != 0) {
                integerPresent(field, value);
            }
            return this;
        }

        Writer integerPresent(int field, long value) {
            varint(((long) field << 3));
            varint(value);
            return this;
        }

        Writer bool(int field, boolean value) {
            return value ? integer(field, 1) : this;
        }

        Writer bytes(int field, byte[] value) {
            if (value.length != 0) {
                message(field, value);
            }
            return this;
        }

        Writer message(int field, byte[] value) {
            varint(((long) field << 3) | 2);
            varint(value.length);
            output.writeBytes(value);
            return this;
        }

        Writer float32(int field, double value) {
            if (value == 0.0) {
                return this;
            }
            varint(((long) field << 3) | 5);
            int bits = Float.floatToIntBits((float) value);
            output.write(bits);
            output.write(bits >>> 8);
            output.write(bits >>> 16);
            output.write(bits >>> 24);
            return this;
        }

        Writer string(int field, String value) {
            return bytes(field, value.getBytes(StandardCharsets.UTF_8));
        }

        byte[] toByteArray() {
            return output.toByteArray();
        }

        private void varint(long value) {
            long remaining = value;
            while ((remaining & ~0x7FL) != 0) {
                output.write((int) ((remaining & 0x7F) | 0x80));
                remaining >>>= 7;
            }
            output.write((int) remaining);
        }
    }

    record LengthDelimitedField(int number, byte[] value) {
    }

    private static final class Cursor {

        private final byte[] value;
        private int position;

        private Cursor(byte[] value) {
            this.value = value;
        }

        private boolean hasRemaining() {
            return position < value.length;
        }

        private long varint() {
            long result = 0;
            for (int shift = 0; shift < 64; shift += 7) {
                require(1);
                int next = Byte.toUnsignedInt(value[position++]);
                result |= (long) (next & 0x7F) << shift;
                if ((next & 0x80) == 0) {
                    return result;
                }
            }
            throw new IllegalArgumentException("Malformed protobuf varint");
        }

        private byte[] lengthDelimited() {
            int length = Math.toIntExact(varint());
            require(length);
            byte[] result = Arrays.copyOfRange(value, position, position + length);
            position += length;
            return result;
        }

        private int fixed32() {
            require(4);
            int result = Byte.toUnsignedInt(value[position])
                    | (Byte.toUnsignedInt(value[position + 1]) << 8)
                    | (Byte.toUnsignedInt(value[position + 2]) << 16)
                    | (Byte.toUnsignedInt(value[position + 3]) << 24);
            position += 4;
            return result;
        }

        private void skip(int wireType) {
            switch (wireType) {
                case 0 -> varint();
                case 1 -> advance(8);
                case 2 -> advance(Math.toIntExact(varint()));
                case 5 -> advance(4);
                default -> throw new IllegalArgumentException("Unsupported protobuf wire type: " + wireType);
            }
        }

        private void advance(int amount) {
            require(amount);
            position += amount;
        }

        private void require(int amount) {
            if (amount < 0 || position + amount > value.length) {
                throw new IllegalArgumentException("Truncated protobuf payload");
            }
        }
    }
}
