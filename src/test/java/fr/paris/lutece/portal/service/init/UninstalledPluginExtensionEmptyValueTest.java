/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.init;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.Map;

import org.eclipse.microprofile.config.spi.ConfigProviderResolver;
import org.junit.jupiter.api.Test;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;

/**
 * An uninstalled plugin key given an empty value (LUT-36318): ignored, instead of making the deployment fail
 */
public class UninstalledPluginExtensionEmptyValueTest
{
    private static final String KEY_EMPTY = "plugins.uninstalled.lut36318empty";
    private static final String KEY_BLANK = "plugins.uninstalled.lut36318blank";
    private static final String KEY_SET = "plugins.uninstalled.lut36318set";

    @Test
    public void testEmptyValue( ) throws Exception
    {
        ClassLoader previous = Thread.currentThread( ).getContextClassLoader( );
        // a configuration of its own, for a class loader of its own: the configuration of the other tests is not touched
        try ( URLClassLoader classLoader = new URLClassLoader( new URL [ 0], getClass( ).getClassLoader( ) ) )
        {
            SmallRyeConfig config = new SmallRyeConfigBuilder( ).forClassLoader( classLoader )
                    .withSources( new PropertiesConfigSource( Map.of( KEY_EMPTY, "", KEY_BLANK, " ", KEY_SET, "1" ), "lut36318", 500 ) ).build( );
            ConfigProviderResolver.instance( ).registerConfig( config, classLoader );
            Thread.currentThread( ).setContextClassLoader( classLoader );
            try
            {
                assertDoesNotThrow( ( ) -> new UninstalledPluginExtension( ).initSystemProperties( null ) );
                assertNull( System.getProperty( KEY_EMPTY ) );
                assertNull( System.getProperty( KEY_BLANK ) );
                assertEquals( "1", System.getProperty( KEY_SET ) );
            }
            finally
            {
                Thread.currentThread( ).setContextClassLoader( previous );
                ConfigProviderResolver.instance( ).releaseConfig( config );
                System.clearProperty( KEY_EMPTY );
                System.clearProperty( KEY_BLANK );
                System.clearProperty( KEY_SET );
            }
        }
    }
}
