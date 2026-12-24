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

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.inject.spi.CDI;

/**
 * When the pool gives no connection (a timeout of a pool exhausted for example), DAOUtil throws an AppException caused by the error of the pool:
 * the null connection is never used (no NullPointerException on setAutoCommit or prepareStatement) and the DAOUtil is released (no "DAOUtil.free()
 * missing" reported by the finalizer) (LUT-36400)
 */
public class DAOUtilConnectionFailureTest extends LuteceTestCase
{
    private static final String FREE_MISSING = "A call to DAOUtil.free() seems to be missing";

    @AfterEach
    public void tearDown( )
    {
        DAOUtil.resetTransactionSynchronizationManagers( );
    }

    /**
     * Outside a transaction: the error of the pool is the cause of the AppException, and nothing is given back to the pool
     */
    @Test
    public void testPoolFailureOutsideTransaction( )
    {
        FailingPoolPlugin plugin = new FailingPoolPlugin( "Lutece" );

        AppException e = assertThrows( AppException.class, ( ) -> new DAOUtil( "SELECT 1", plugin ) );

        assertSame( plugin._connectionService._error, e.getCause( ), "the error of the pool is the cause" );
        assertEquals( 1, plugin._connectionService._nAttempts.get( ) );
        assertEquals( 0, plugin._connectionService._nFreed.get( ), "no null connection given back to the pool" );
    }

    /**
     * In a transaction managed by the container, on a pool managed by the container: the error of the pool is the cause of the AppException, not a
     * NullPointerException on setAutoCommit
     */
    @Test
    public void testPoolFailureInAContainerManagedTransaction( )
    {
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ActiveContainerTransaction( ) ) );
        FailingPoolPlugin plugin = new FailingPoolPlugin( TransactionSynchronizationManager.MANAGED_CONNECTION_POOL_PROVIDER );

        AppException e = assertThrows( AppException.class, ( ) -> new DAOUtil( "SELECT 1", plugin ) );

        assertSame( plugin._connectionService._error, e.getCause( ), "the error of the pool is the cause, not a NullPointerException" );
        assertEquals( 1, plugin._connectionService._nAttempts.get( ) );
        assertEquals( 0, plugin._connectionService._nFreed.get( ), "no null connection given back to the pool" );
    }

    /**
     * A DAOUtil whose connection could not be obtained is released: the finalizer does not report it, while it reports a DAOUtil really left
     * unfreed
     */
    @Test
    public void testFailedDAOUtilIsReleased( ) throws InterruptedException
    {
        String strFailed = "SELECT 'failed-" + UUID.randomUUID( ) + "'";
        String strControl = "SELECT 'control-" + UUID.randomUUID( ) + "'";

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            failingDAOUtils( strFailed );
            unfreedDAOUtil( strControl );

            for ( int i = 0; i < 100 && capture.getErrors( ).stream( ).noneMatch( s -> s.contains( strControl ) ); i++ )
            {
                System.gc( );
                System.runFinalization( );
                Thread.sleep( 50 );
            }
            System.gc( );
            System.runFinalization( );

            assertTrue( capture.getErrors( ).stream( ).anyMatch( s -> s.contains( FREE_MISSING ) && s.contains( strControl ) ),
                    "the control DAOUtil, never freed, is reported by the finalizer" );
            assertFalse( capture.getErrors( ).stream( ).anyMatch( s -> s.contains( FREE_MISSING ) && s.contains( strFailed ) ),
                    "a DAOUtil whose connection could not be obtained is not reported" );
        }
    }

    private static void failingDAOUtils( String strSQL )
    {
        FailingPoolPlugin plugin = new FailingPoolPlugin( "Lutece" );
        for ( int i = 0; i < 3; i++ )
        {
            assertThrows( AppException.class, ( ) -> new DAOUtil( strSQL, plugin ) );
        }
        DAOUtil.setTransactionSynchronizationManagers( List.of( new ActiveContainerTransaction( ) ) );
        FailingPoolPlugin managedPlugin = new FailingPoolPlugin( TransactionSynchronizationManager.MANAGED_CONNECTION_POOL_PROVIDER );
        for ( int i = 0; i < 3; i++ )
        {
            assertThrows( AppException.class, ( ) -> new DAOUtil( strSQL, managedPlugin ) );
        }
        DAOUtil.resetTransactionSynchronizationManagers( );
    }

    @SuppressWarnings( "resource" )
    private static void unfreedDAOUtil( String strSQL )
    {
        // never freed on purpose: the finalizer reports it
        new DAOUtil( strSQL, new FakeConnectionPlugin( ) );
    }

    /**
     * A transaction managed by the container, active only in the tests that set it, registering through the transaction synchronization manager
     * of the core
     */
    private static class ActiveContainerTransaction implements ITransactionSynchronizationManager
    {
        @Override
        public boolean isSynchronizationActive( )
        {
            return true;
        }

        @Override
        public TransactionSynchronizationContext registerSynchronization( TransactionSynchronizationContext context ) throws SQLException
        {
            return CDI.current( ).select( TransactionSynchronizationManager.class ).get( ).registerSynchronization( context );
        }
    }

    /**
     * A pool that gives no connection, as a pool exhausted whose wait times out
     */
    private static class FailingConnectionService extends PluginConnectionService
    {
        private final String _strPoolProvider;
        private final SQLException _error = new SQLException( "J2CA0045E: Connection not available (simulated)" );
        private final AtomicInteger _nAttempts = new AtomicInteger( );
        private final AtomicInteger _nFreed = new AtomicInteger( );

        FailingConnectionService( String strPoolProvider )
        {
            super( "failing-test" );
            _strPoolProvider = strPoolProvider;
        }

        @Override
        public Connection getConnection( )
        {
            _nAttempts.incrementAndGet( );
            return null;
        }

        @Override
        public Connection getConnectionOrThrow( ) throws SQLException
        {
            _nAttempts.incrementAndGet( );
            throw _error;
        }

        @Override
        public void freeConnection( Connection conn )
        {
            _nFreed.incrementAndGet( );
        }

        @Override
        public String getPoolProvider( )
        {
            return _strPoolProvider;
        }
    }

    private static class FailingPoolPlugin extends TestPlugin
    {
        private static final long serialVersionUID = 1L;
        private final transient FailingConnectionService _connectionService;

        FailingPoolPlugin( String strPoolProvider )
        {
            _connectionService = new FailingConnectionService( strPoolProvider );
        }

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return _connectionService;
        }
    }

    /**
     * A plugin whose pool gives a connection that does nothing
     */
    private static class FakeConnectionPlugin extends TestPlugin
    {
        private static final long serialVersionUID = 1L;

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return new PluginConnectionService( "fake-test" )
            {
                @Override
                public Connection getConnectionOrThrow( )
                {
                    return fakeConnection( );
                }

                @Override
                public void freeConnection( Connection conn )
                {
                    // nothing to give back
                }
            };
        }
    }

    private abstract static class TestPlugin extends Plugin
    {
        private static final long serialVersionUID = 1L;

        TestPlugin( )
        {
            setName( "daoutil-failure-test" );
        }

        @Override
        public void init( )
        {
            // nothing to initialize
        }
    }

    private static Connection fakeConnection( )
    {
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance( PreparedStatement.class.getClassLoader( ), new Class<?> [ ] {
                PreparedStatement.class
        }, ( proxy, method, args ) -> null );
        return (Connection) Proxy.newProxyInstance( Connection.class.getClassLoader( ), new Class<?> [ ] {
                Connection.class
        }, ( proxy, method, args ) -> method.getName( ).startsWith( "prepareStatement" ) ? statement : null );
    }
}
