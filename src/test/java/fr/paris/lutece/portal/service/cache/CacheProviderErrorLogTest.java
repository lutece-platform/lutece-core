/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.cache;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

import javax.cache.Cache;
import javax.cache.CacheException;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A provider that fails is told once, without the key: the key of a page holds the name of the user and the parameters of the request
 */
public class CacheProviderErrorLogTest extends LuteceTestCase
{
    private static final class JunitCache extends AbstractCacheableService<String, String>
    {
        @Override
        public String getName( )
        {
            return "junitProviderErrorCache";
        }
    }

    @Test
    public void testKeyIsNotWritten( ) throws Exception
    {
        JunitCache service = new JunitCache( );
        Object broken = Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] { Cache.class }, ( proxy, method, args ) -> {
            if ( "isClosed".equals( method.getName( ) ) )
            {
                return false;
            }
            throw new CacheException( "canary" );
        } );
        set( service, "_cache", broken );
        set( service, "_bDisabled", false );

        try ( LogCapture log = new LogCapture( CacheConfigUtil.CACHE_LOGGER_NAME ) )
        {
            for ( int i = 0; i < 5; i++ )
            {
                assertNull( service.get( "[user:canary]" ) );
            }
            assertEquals( 1, log.messages( Level.WARN ).size( ) );
            for ( Level level : new Level [ ] { Level.WARN, Level.DEBUG } )
            {
                assertTrue( log.messages( level ).stream( ).noneMatch( s -> s.contains( "canary" ) ) );
            }
        }
    }

    private static void set( Object service, String strField, Object value ) throws ReflectiveOperationException
    {
        Field field = AbstractCacheableService.class.getDeclaredField( strField );
        field.setAccessible( true );
        field.set( service, value );
    }
}
