/*
 * Copyright 2026 The Netty Project
 *
 * The Netty Project licenses this file to you under the Apache License,
 * version 2.0 (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations
 * under the License.
 */
package io.netty.handler.codec.http.multipart;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder.NotEnoughDataDecoderException;
import io.netty.util.CharsetUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class HttpPostMultiPartRequestDecoderTest {

    private static String repeat(char c, int length) {
        char[] chars = new char[length];
        Arrays.fill(chars, c);
        return new String(chars);
    }

    private static FullHttpRequest multipartRequest(String contentType, String body) {
        FullHttpRequest req = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.POST, "/",
                Unpooled.copiedBuffer(body, CharsetUtil.US_ASCII));
        req.headers().set(HttpHeaderNames.CONTENT_TYPE, contentType);
        return req;
    }

    private static String simpleBody(String boundary) {
        return "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"foo\"\r\n" +
                "\r\n" +
                "bar\r\n" +
                "--" + boundary + "--\r\n";
    }

    @Test
    public void testBoundaryLengthLimit() {
        // Mixed factory: in this version the memory-only factory does not track (and so never releases) its data
        HttpDataFactory factory = new DefaultHttpDataFactory();
        String boundary = repeat('a', HttpPostRequestDecoder.MAX_BOUNDARY_LENGTH);
        for (String contentType : new String[] {
                "multipart/form-data; boundary=" + boundary,
                "multipart/form-data; boundary=\"" + boundary + "\"" }) {
            FullHttpRequest req = multipartRequest(contentType, simpleBody(boundary));
            try {
                HttpPostRequestDecoder decoder = new HttpPostRequestDecoder(factory, req);
                try {
                    assertEquals(1, decoder.getBodyHttpDatas().size());
                    assertEquals("foo", decoder.getBodyHttpDatas().get(0).getName());
                } finally {
                    decoder.destroy();
                }
            } finally {
                assertTrue(req.release());
            }
        }

        final String longBoundary = boundary + 'a';
        for (String contentType : new String[] {
                "multipart/form-data; boundary=" + longBoundary,
                "multipart/form-data; boundary=\"" + longBoundary + "\"" }) {
            final FullHttpRequest req = multipartRequest(contentType, simpleBody(longBoundary));
            try {
                assertThrows(HttpPostRequestDecoder.ErrorDataDecoderException.class, new Executable() {
                    @Override
                    public void execute() {
                        new HttpPostRequestDecoder(req);
                    }
                });
                assertThrows(HttpPostRequestDecoder.ErrorDataDecoderException.class, new Executable() {
                    @Override
                    public void execute() {
                        new HttpPostMultipartRequestDecoder(req);
                    }
                });
            } finally {
                assertTrue(req.release());
            }
        }
    }

    @Test
    public void testMixedBoundaryLengthLimit() {
        String mixedBoundary = repeat('b', HttpPostRequestDecoder.MAX_BOUNDARY_LENGTH + 1);
        String body = "--a\r\n" +
                "Content-Disposition: form-data; name=\"files\"\r\n" +
                "Content-Type: multipart/mixed; boundary=" + mixedBoundary + "\r\n" +
                "\r\n" +
                "--" + mixedBoundary + "\r\n" +
                "Content-Disposition: file; filename=\"file1.txt\"\r\n" +
                "Content-Type: text/plain\r\n" +
                "\r\n" +
                "contents\r\n" +
                "--" + mixedBoundary + "--\r\n" +
                "--a--\r\n";
        final FullHttpRequest req = multipartRequest("multipart/form-data; boundary=a", body);
        try {
            assertThrows(HttpPostRequestDecoder.ErrorDataDecoderException.class, new Executable() {
                @Override
                public void execute() {
                    new HttpPostRequestDecoder(new DefaultHttpDataFactory(), req);
                }
            });
        } finally {
            assertTrue(req.release());
        }
    }

    @Test
    public void testLargeBodyWithRepetitiveBoundary() throws IOException {
        // Boundary and body consist almost entirely of the same byte, which is the worst case for a naive search
        String boundary = repeat('-', HttpPostRequestDecoder.MAX_BOUNDARY_LENGTH - 1) + 'x';
        String value = repeat('-', 1024 * 1024);
        String body = "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"file\"; filename=\"file.txt\"\r\n" +
                "Content-Type: text/plain\r\n" +
                "\r\n" +
                value + "\r\n" +
                "--" + boundary + "--\r\n";
        FullHttpRequest req = multipartRequest("multipart/form-data; boundary=" + boundary, body);
        HttpDataFactory factory = new DefaultHttpDataFactory();
        try {
            HttpPostRequestDecoder decoder = new HttpPostRequestDecoder(factory, req);
            try {
                assertEquals(1, decoder.getBodyHttpDatas().size());
                FileUpload upload = (FileUpload) decoder.getBodyHttpData("file");
                assertEquals(value, upload.getString(CharsetUtil.US_ASCII));
            } finally {
                decoder.destroy();
            }
        } finally {
            assertTrue(req.release());
        }
    }

    @Test
    public void testDecodeFullHttpRequestWithOptionalParameters() {
        String content = "\n--861fbeab-cd20-470c-9609-d40a0f704466\r\n" +
                "content-disposition: form-data; " +
                "name=\"file\"; filename=\"myfile.ogg\"\r\n" +
                "content-type: audio/ogg; codecs=opus; charset=UTF8\r\ncontent-transfer-encoding: binary\r\n" +
                "\r\n\u0001\u0002\u0003\u0004\r\n--861fbeab-cd20-470c-9609-d40a0f704466--\r\n\",\n";

        FullHttpRequest req = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.POST, "/upload",
                Unpooled.copiedBuffer(content, CharsetUtil.US_ASCII));
        req.headers().set("content-type", "multipart/form-data; boundary=861fbeab-cd20-470c-9609-d40a0f704466");
        req.headers().set("content-length", content.length());

        HttpPostMultipartRequestDecoder test = new HttpPostMultipartRequestDecoder(req);
        FileUpload httpData = (FileUpload) test.getBodyHttpDatas("file").get(0);
        assertEquals("audio/ogg", httpData.getContentType());
        test.destroy();
        assertTrue(req.release());
    }

    @Test
    public void testFindDelimiterAdversarial() {
        // The previous naive search was O(n*m) for this input, which would take minutes with these sizes.
        final String delimiter = repeat('-', 20000) + 'x';
        final ByteBuf buffer = Unpooled.copiedBuffer(repeat('-', 4 * 1024 * 1024), CharsetUtil.US_ASCII);
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(10), new Executable() {
                @Override
                public void execute() {
                    // Not found: the delimiter no longer fits from (length - delimiter length + 1) on
                    assertEquals(-(4 * 1024 * 1024 - 20000),
                            HttpPostMultipartRequestDecoder.findDelimiter(buffer, delimiter, 0));
                }
            });
        } finally {
            buffer.release();
        }
    }

    @Test
    public void testFindDelimiterAdversarialFound() {
        final String delimiter = repeat('-', 19999) + 'x';
        final ByteBuf buffer = Unpooled.buffer();
        buffer.writeByte('a');
        buffer.writeCharSequence(repeat('-', 4 * 1024 * 1024), CharsetUtil.US_ASCII);
        buffer.writeByte('x');
        buffer.writeCharSequence(delimiter, CharsetUtil.US_ASCII);
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(10), new Executable() {
                @Override
                public void execute() {
                    assertEquals(4 * 1024 * 1024 + 1 - 19999,
                            HttpPostMultipartRequestDecoder.findDelimiter(buffer, delimiter, 0));
                }
            });
        } finally {
            buffer.release();
        }
    }

    @Test
    public void testFindDelimiterMatchesNaive() {
        Random random = new Random(0);
        char[] alphabet = {'-', '-', '-', 'x', '\r', '\n'};
        for (int iteration = 0; iteration < 200000; iteration++) {
            String delimiter = randomString(random, alphabet, 1 + random.nextInt(6));
            String data = randomString(random, alphabet, random.nextInt(30));
            int readerIndex = random.nextInt(3);
            ByteBuf buffer = Unpooled.buffer(readerIndex + data.length());
            try {
                buffer.writeZero(readerIndex);
                buffer.writeCharSequence(data, CharsetUtil.US_ASCII);
                buffer.readerIndex(readerIndex);
                int offset = random.nextInt(data.length() + 2);
                String message = "data=" + escape(data) + " delimiter=" + escape(delimiter) +
                        " readerIndex=" + readerIndex + " offset=" + offset;
                int expected;
                try {
                    expected = naiveFindDelimiter(buffer, delimiter, offset);
                } catch (NotEnoughDataDecoderException e) {
                    expected = Integer.MIN_VALUE;
                }
                int actual;
                try {
                    actual = HttpPostMultipartRequestDecoder.findDelimiter(buffer, delimiter, offset);
                } catch (NotEnoughDataDecoderException e) {
                    actual = Integer.MIN_VALUE;
                }
                assertEquals(expected, actual, message);
                assertEquals(readerIndex, buffer.readerIndex(), message);
            } finally {
                buffer.release();
            }
        }
    }

    private static String randomString(Random random, char[] alphabet, int length) {
        char[] chars = new char[length];
        for (int i = 0; i < length; i++) {
            chars[i] = alphabet[random.nextInt(alphabet.length)];
        }
        return new String(chars);
    }

    private static String escape(String s) {
        return s.replace("\r", "\\r").replace("\n", "\\n");
    }

    /**
     * The previous (quadratic) implementation of {@link HttpPostMultipartRequestDecoder#findDelimiter}, for comparison.
     */
    private static int naiveFindDelimiter(ByteBuf undecodedChunk, String delimiter, int offset) {
        final int startReaderIndex = undecodedChunk.readerIndex();
        final int delimeterLength = delimiter.length();
        final int toRead = undecodedChunk.readableBytes();
        int newOffset = offset;
        boolean delimiterNotFound = true;
        while (delimiterNotFound && newOffset + delimeterLength <= toRead) {
            int posFirstChar = undecodedChunk
                .bytesBefore(startReaderIndex + newOffset, toRead - newOffset,
                             (byte) delimiter.codePointAt(0));
            if (posFirstChar == -1) {
                newOffset = toRead;
                return -newOffset;
            }
            newOffset = posFirstChar + newOffset;
            if (newOffset + delimeterLength > toRead) {
                return -newOffset;
            }
            delimiterNotFound = false;
            for (int index = 1; index < delimeterLength; index++) {
                if (undecodedChunk.getByte(startReaderIndex + newOffset + index) != delimiter.codePointAt(index)) {
                    newOffset++;
                    delimiterNotFound = true;
                    break;
                }
            }
        }
        if (delimiterNotFound || newOffset + delimeterLength > toRead) {
            if (newOffset == 0) {
                throw new NotEnoughDataDecoderException();
            }
            return -newOffset;
        }
        return newOffset;
    }
}
