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
package fr.paris.lutece.util.sql;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.config.Configurator;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The message of the finalizer for a DAOUtil that was not freed names the caller that created it when the SQL debug logger of the plugin is
 * enabled; otherwise nothing is captured and the message tells which logger to enable (LUT-36400)
 */
public class DAOUtilFreeMissingTest extends LuteceTestCase
{
    private static final String FREE_MISSING = "A call to DAOUtil.free() seems to be missing";
    private static final String PLUGIN_DEBUG = "daoutil-free-debug-test";
    private static final String PLUGIN_NO_DEBUG = "daoutil-free-nodebug-test";

    /**
     * In debug mode the message names the caller (this test class)
     */
    @Test
    public void testCallerInDebugMode( ) throws Exception
    {
        String strLogger = "lutece.debug.sql." + PLUGIN_DEBUG;
        Level previous = LogManager.getLogger( strLogger ).getLevel( );
        Configurator.setLevel( strLogger, Level.DEBUG );
        try
        {
            String strMessage = finalizerMessage( PLUGIN_DEBUG );
            assertTrue( strMessage.contains( "created by " + DAOUtilFreeMissingTest.class.getName( ) + ".unfreedDAOUtil(" ), strMessage );
        }
        finally
        {
            Configurator.setLevel( strLogger, previous );
        }
    }

    /**
     * Outside debug mode nothing is captured, and the message tells which logger to enable
     */
    @Test
    public void testNoCaptureOutsideDebugMode( ) throws Exception
    {
        try ( DAOUtil daoUtil = new DAOUtil( "SELECT 1", new FakeConnectionPlugin( PLUGIN_NO_DEBUG ) ) )
        {
            Field field = DAOUtil.class.getDeclaredField( "_creationPoint" );
            field.setAccessible( true );
            assertNull( field.get( daoUtil ), "no stack captured outside debug mode" );
        }

        String strMessage = finalizerMessage( PLUGIN_NO_DEBUG );
        assertFalse( strMessage.contains( "created by" ), strMessage );
        assertTrue( strMessage.contains( "enable the logger lutece.debug.sql." + PLUGIN_NO_DEBUG + " to get the caller" ), strMessage );
    }

    /**
     * Leaves a DAOUtil unfreed and waits for the message of the finalizer
     */
    private static String finalizerMessage( String strPluginName ) throws InterruptedException
    {
        String strSQL = "SELECT '" + UUID.randomUUID( ) + "'";
        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            unfreedDAOUtil( strSQL, strPluginName );
            for ( int i = 0; i < 100; i++ )
            {
                for ( String strError : capture.getErrors( ) )
                {
                    if ( strError.contains( FREE_MISSING ) && strError.contains( strSQL ) )
                    {
                        return strError;
                    }
                }
                System.gc( );
                System.runFinalization( );
                Thread.sleep( 50 );
            }
        }
        fail( "the finalizer did not report the unfreed DAOUtil" );
        return null;
    }

    @SuppressWarnings( "resource" )
    private static void unfreedDAOUtil( String strSQL, String strPluginName )
    {
        // never freed on purpose: the finalizer reports it
        new DAOUtil( strSQL, new FakeConnectionPlugin( strPluginName ) );
    }

    /**
     * A plugin whose pool gives a connection that does nothing
     */
    private static class FakeConnectionPlugin extends Plugin
    {
        private static final long serialVersionUID = 1L;

        FakeConnectionPlugin( String strName )
        {
            setName( strName );
        }

        @Override
        public void init( )
        {
            // nothing to initialize
        }

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return new PluginConnectionService( "fake-test" )
            {
                @Override
                public Connection getConnectionOrThrow( )
                {
                    PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance( PreparedStatement.class.getClassLoader( ),
                            new Class<?> [ ] {
                                    PreparedStatement.class
                            }, ( proxy, method, args ) -> null );
                    return (Connection) Proxy.newProxyInstance( Connection.class.getClassLoader( ), new Class<?> [ ] {
                            Connection.class
                    }, ( proxy, method, args ) -> method.getName( ).startsWith( "prepareStatement" ) ? statement : null );
                }

                @Override
                public void freeConnection( Connection conn )
                {
                    // nothing to give back
                }
            };
        }
    }
}
