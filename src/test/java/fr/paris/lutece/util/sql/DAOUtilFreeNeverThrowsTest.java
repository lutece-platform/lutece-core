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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * DAOUtil.free( ) never throws and always gives the connection back, even when the driver fails to close the statement, as MariaDB Connector/J
 * does under Open Liberty after a constraint violation (NullPointerException in getMoreResults) (LUT-36408)
 */
public class DAOUtilFreeNeverThrowsTest extends LuteceTestCase
{
    private static final String SQL_INSERT = "INSERT INTO daoutil_free_test ( id ) VALUES ( ? )";

    /**
     * A violation expected by the caller, then a statement that cannot be closed: false is returned, close( ) does not throw and the connection is
     * given back
     */
    @Test
    public void testCloseFailureAfterExpectedViolation( )
    {
        FailingClosePlugin plugin = new FailingClosePlugin( "daoutil-free-violation-test", new SQLIntegrityConstraintViolationException( "duplicate" ),
                new NullPointerException( "Cannot read field \"results\" because \"this\" is null" ) );

        assertDoesNotThrow( ( ) -> {
            try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, plugin ) )
            {
                daoUtil.setInt( 1, 1 );
                assertFalse( daoUtil.executeUpdateUnlessConstraintViolation( ) );
            }
        } );
        assertEquals( 1, plugin._nFreedConnections.get( ) );
    }

    /**
     * A statement whose close( ) throws an SQLException outside any violation: free( ) does not throw and the connection is given back
     */
    @Test
    public void testCloseFailureWithoutViolation( )
    {
        FailingClosePlugin plugin = new FailingClosePlugin( "daoutil-free-close-test", null, new SQLException( "close failed" ) );

        assertDoesNotThrow( ( ) -> {
            DAOUtil daoUtil = new DAOUtil( SQL_INSERT, plugin );
            daoUtil.setInt( 1, 1 );
            daoUtil.executeUpdate( );
            daoUtil.free( );
        } );
        assertEquals( 1, plugin._nFreedConnections.get( ) );
    }

    /**
     * A plugin whose pool gives a connection with a statement that fails to execute (optionally) and always fails to close
     */
    private static class FailingClosePlugin extends Plugin
    {
        private static final long serialVersionUID = 1L;
        private final transient Exception _executeFailure;
        private final transient Exception _closeFailure;
        private final transient AtomicInteger _nFreedConnections = new AtomicInteger( );

        FailingClosePlugin( String strName, Exception executeFailure, Exception closeFailure )
        {
            setName( strName );
            _executeFailure = executeFailure;
            _closeFailure = closeFailure;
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
                            }, ( proxy, method, args ) -> {
                                if ( "executeUpdate".equals( method.getName( ) ) )
                                {
                                    if ( _executeFailure != null )
                                    {
                                        throw _executeFailure;
                                    }
                                    return 1;
                                }
                                if ( "close".equals( method.getName( ) ) )
                                {
                                    throw _closeFailure;
                                }
                                return null;
                            } );
                    return (Connection) Proxy.newProxyInstance( Connection.class.getClassLoader( ), new Class<?> [ ] {
                            Connection.class
                    }, ( proxy, method, args ) -> method.getName( ).startsWith( "prepareStatement" ) ? statement : null );
                }

                @Override
                public void freeConnection( Connection conn )
                {
                    _nFreedConnections.incrementAndGet( );
                }
            };
        }
    }
}
