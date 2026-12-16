/*
 * Copyright 2016 The Netty Project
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

import io.netty.handler.codec.http.HttpConstants;
import org.junit.Assert;
import org.junit.Test;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class MemoryFileUploadTest {

    @Test
    public final void testMemoryFileUploadEquals() {
        MemoryFileUpload f1 =
                new MemoryFileUpload("m1", "m1", "application/json", null, null, 100);
        Assert.assertEquals(f1, f1);
    }

    @Test
    public void filenameCannotContainIllegalCharacters() {
        byte[] illegalChars = {
                0x00,
                HttpConstants.CR,
                HttpConstants.LF,
                0x19,
                HttpConstants.DEL,
                HttpConstants.DOUBLE_QUOTE,
                HttpConstants.BACKSLASH
        };
        for (byte illegal : illegalChars) {
            assertIllegalFilename(((char) illegal) + "f");
            assertIllegalFilename("f" + ((char) illegal) + "f");
            assertIllegalFilename("f" + ((char) illegal));
        }
    }

    private static void assertIllegalFilename(String filename) {
        try {
            new MemoryFileUpload("f", filename, "plain/text", null, null, 0);
            fail("Expected IllegalArgumentException for filename: " + filename);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Illegal filename character"));
        }
    }

    @Test
    public void contentTypeCannotContainIllegalCharacters() {
        byte[] illegalChars = {
                0x00,
                HttpConstants.CR,
                HttpConstants.LF,
                0x19,
                HttpConstants.DEL
        };
        for (byte illegal : illegalChars) {
            assertIllegalContentType(((char) illegal) + "text/plain");
            assertIllegalContentType("text/plain" + ((char) illegal) + " charset=\"us-ascii\"");
            assertIllegalContentType("text/plain" + ((char) illegal));
        }
    }

    @Test
    public void contentTypeCannotStartWithSpaceOrTabCharacter() {
        assertIllegalContentType(" text/plain");
        assertIllegalContentType("\ttext/plain");
    }

    private static void assertIllegalContentType(String contentType) {
        assertRejectedContentType(contentType, "Illegal Content-Type character");
    }

    @Test
    public void contentTypeCannotHaveMalformedGrammar() {
        String[] malformedContentTypes = {
                "",
                "text",
                "text;plain",
                "text;plain/octet-stream",
                "text; charset=\"utf/8\"; charset=us-ascii",
                "text/",
                "text/;",
                "/plain"
        };
        for (String contentType : malformedContentTypes) {
            assertMalformedContentType(contentType);
        }
    }

    private static void assertMalformedContentType(String contentType) {
        assertRejectedContentType(contentType, "Malformed content type value");
    }

    private static void assertRejectedContentType(String contentType, String message) {
        try {
            new MemoryFileUpload("f", "f.txt", contentType, null, null, 0);
            fail("Expected IllegalArgumentException for content type: " + contentType);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains(message));
        }
    }

    @Test
    public void contentTypeAllowsWhitespaceQuotesAndObsText() {
        assertValidContentType("text/plain; charset=\"us-ascii\"");
        assertValidContentType("text/plain;\tcharset=us-ascii");
        assertValidContentType("text/plain; name=\"é\"");
        assertValidContentType("t/p;");
        assertValidContentType("t/p; ");
        assertValidContentType("t/p");
    }

    private static void assertValidContentType(String contentType) {
        Assert.assertEquals(contentType,
                new MemoryFileUpload("f", "f.txt", contentType, null, null, 0).getContentType());
    }
}
