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
package io.netty.handler.codec.http;

import io.netty.channel.CombinedChannelDuplexHandler;

import java.lang.reflect.Field;

/**
 * Test helpers for {@link HttpObjectDecoder}.
 */
final class HttpObjectDecoderTestUtils {

    private HttpObjectDecoderTestUtils() {
    }

    /**
     * Overrides the {@link HttpObjectDecoder#PROP_RFC9112_TRANSFER_ENCODING} process-wide default for the given
     * decoder, so that the RFC 7230 behaviour can be tested without changing the system property.
     */
    static void setUseRfc9112TransferEncoding(HttpObjectDecoder decoder, boolean useRfc9112TransferEncoding)
            throws Exception {
        Field field = HttpObjectDecoder.class.getDeclaredField("useRfc9112TransferEncoding");
        field.setAccessible(true);
        field.setBoolean(decoder, useRfc9112TransferEncoding);
    }

    /**
     * Overrides the {@link HttpObjectDecoder#PROP_DEFAULT_STRICT_LINE_PARSING} process-wide default for the given
     * decoder, so that the lenient (lone LF accepting) line parsing can be tested without changing the system
     * property.
     */
    static void setStrictLineParsing(HttpObjectDecoder decoder, boolean strictLineParsing) throws Exception {
        Field strictCheck = HttpObjectDecoder.class.getDeclaredField("THROW_INVALID_LINE_SEPARATOR");
        strictCheck.setAccessible(true);
        Field field = HttpObjectDecoder.class.getDeclaredField("defaultStrictCRLFCheck");
        field.setAccessible(true);
        field.set(decoder, strictLineParsing ? strictCheck.get(null) : null);
    }

    /**
     * Same as {@link #setUseRfc9112TransferEncoding(HttpObjectDecoder, boolean)} but for the decoder that is
     * wrapped by the given {@link HttpServerCodec}.
     */
    static void setUseRfc9112TransferEncoding(HttpServerCodec codec, boolean useRfc9112TransferEncoding)
            throws Exception {
        Field field = CombinedChannelDuplexHandler.class.getDeclaredField("inboundHandler");
        field.setAccessible(true);
        setUseRfc9112TransferEncoding((HttpObjectDecoder) field.get(codec), useRfc9112TransferEncoding);
    }
}
