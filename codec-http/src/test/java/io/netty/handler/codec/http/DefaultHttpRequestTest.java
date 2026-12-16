/*
 * Copyright 2012 The Netty Project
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
package io.netty.handler.codec.http;

import io.netty.buffer.Unpooled;
import io.netty.util.AsciiString;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collection;

import static io.netty.handler.codec.http.HttpHeadersTestUtils.of;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class DefaultHttpRequestTest {
    public static Collection<String> invalidUris() {
        return Arrays.asList(
                "http://localhost/\r\n",
                "/r\r\n?q=1",
                "http://localhost/\r\n?q=1",
                "/r\r\n/?q=1",
                "http://localhost/\r\n/?q=1",
                "/r\r\n",
                "http://localhost/ HTTP/1.1\r\n\r\nPOST /p HTTP/1.1\r\n\r\n",
                "/r HTTP/1.1\r\n\r\nPOST /p HTTP/1.1\r\n\r\n",
                "/ path",
                "/path ",
                " /path",
                "http://localhost/ ",
                " http://localhost/",
                "http://local host/"
        );
    }

    public static Collection<String> invalidMethods() {
        return Arrays.asList(
                "GET ",
                " GET",
                "G ET",
                " GET ",
                "GET\r",
                "GET\n",
                "GET\r\n",
                "GE\rT",
                "GE\nT",
                "GE\r\nT",
                "\rGET",
                "\nGET",
                "\r\nGET",
                " \r\nGET",
                "\r \nGET",
                "\r\n GET",
                "\r\nGET ",
                "\nGET ",
                "\rGET ",
                "\r GET",
                " \rGET",
                "\nGET ",
                "\n GET",
                " \nGET",
                "GET \n",
                "GET \r",
                " GET\r",
                " GET\r",
                "GET \n",
                " GET\n",
                " GET\n",
                "GE\nT ",
                "GE\rT ",
                " GE\rT",
                " GE\rT",
                "GE\nT ",
                " GE\nT",
                " GE\nT"
        );
    }

    public static Collection<String> validUris() {
        return Arrays.asList(
                "/",
                "/path",
                "/path?query=value",
                "http://localhost/",
                "http://localhost/path",
                "*"
        );
    }

    public static Collection<String> validMethods() {
        return Arrays.asList(
                "GET",
                "POST",
                "PUT",
                "HEAD",
                "DELETE",
                "OPTIONS",
                "CONNECT",
                "TRACE",
                "PATCH",
                "QUERY"
        );
    }

    private static HttpMethod methodWithAsciiName(final String method) {
        return new HttpMethod("GET") {
            @Override
            public AsciiString asciiName() {
                return new AsciiString(method);
            }
        };
    }

    @Test
    public void constructorMustRejectIllegalUrisByDefault() {
        for (String uri : invalidUris()) {
            try {
                new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri);
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            try {
                new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri, false);
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            try {
                new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri, new DefaultHttpHeaders());
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void fullRequestConstructorsMustRejectIllegalUrisByDefault() {
        for (String uri : invalidUris()) {
            try {
                new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri);
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            try {
                new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri, false);
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            try {
                new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri, Unpooled.EMPTY_BUFFER,
                        new DefaultHttpHeaders(), new DefaultHttpHeaders());
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void setUriMustRejectIllegalUrisByDefault() {
        for (String uri : invalidUris()) {
            DefaultHttpRequest request = new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/");
            try {
                request.setUri(uri);
                fail("Expected IllegalArgumentException for URI: " + uri);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            assertEquals("/", request.uri());
        }
    }

    @Test
    public void setUriOnFullRequestMustRejectIllegalUrisByDefault() {
        for (String uri : invalidUris()) {
            DefaultFullHttpRequest request =
                    new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/safe");
            try {
                try {
                    request.setUri(uri);
                    fail("Expected IllegalArgumentException for URI: " + uri);
                } catch (IllegalArgumentException expected) {
                    // expected
                }
                // A rejected URI must not have been stored.
                assertEquals("/safe", request.uri());
            } finally {
                request.release();
            }
        }
    }

    @Test
    public void constructorMustAcceptValidUris() {
        for (String uri : validUris()) {
            new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, uri);
        }
    }

    @Test
    public void setUriMustAcceptValidUris() {
        for (String uri : validUris()) {
            new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/").setUri(uri);
        }
    }

    @Test
    public void constructorMustRejectIllegalHttpMethodByDefault() {
        for (String method : invalidMethods()) {
            try {
                new DefaultHttpRequest(HttpVersion.HTTP_1_1, methodWithAsciiName(method), "/");
                fail("Expected IllegalArgumentException for method: " + method);
            } catch (IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void setMethodMustRejectIllegalHttpMethodByDefault() {
        for (String method : invalidMethods()) {
            DefaultHttpRequest request = new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/");
            try {
                request.setMethod(methodWithAsciiName(method));
                fail("Expected IllegalArgumentException for method: " + method);
            } catch (IllegalArgumentException expected) {
                // expected
            }
            assertSame(HttpMethod.GET, request.method());
        }
    }

    @Test
    public void constructorMustAcceptAllHttpMethods() {
        for (String method : validMethods()) {
            new DefaultHttpRequest(HttpVersion.HTTP_1_0, methodWithAsciiName(method), "/");

            new DefaultHttpRequest(HttpVersion.HTTP_1_0, new HttpMethod(method), "/");
        }
    }

    @Test
    public void setMethodMustAcceptAllHttpMethods() {
        for (String method : validMethods()) {
            DefaultHttpRequest request = new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/");

            request.setMethod(methodWithAsciiName(method));

            request.setMethod(new HttpMethod(method));
        }
    }

    @Test
    public void testHeaderRemoval() {
        HttpMessage m = new DefaultHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, "/");
        HttpHeaders h = m.headers();

        // Insert sample keys.
        for (int i = 0; i < 1000; i ++) {
            h.set(of(String.valueOf(i)), AsciiString.EMPTY_STRING);
        }

        // Remove in reversed order.
        for (int i = 999; i >= 0; i --) {
            h.remove(of(String.valueOf(i)));
        }

        // Check if random access returns nothing.
        for (int i = 0; i < 1000; i ++) {
            assertNull(h.get(of(String.valueOf(i))));
        }

        // Check if sequential access returns nothing.
        assertTrue(h.isEmpty());
    }
}
