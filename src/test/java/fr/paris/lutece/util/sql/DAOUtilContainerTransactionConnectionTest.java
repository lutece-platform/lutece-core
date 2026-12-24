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
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockTransactionSynchronizationRegistry;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

/**
 * In a transaction managed by the container, on a pool managed by the container, the DAOUtil of the transaction share one connection per pool,
 * kept as a resource of the transaction and given back once after its completion (LUT-36401). The pools of the tests give connections of the test
 * database and play the part of the container: at the release they commit or roll back the connection according to the status of the
 * transaction. The number of connections is checked before a read of the written table: a DAOUtil on another connection would wait for the
 * locks of the previous ones.
 */
public class DAOUtilContainerTransactionConnectionTest extends LuteceTestCase
{
    private static final String KEY = "core.test.jta.connection";
    private static final String SQL_INSERT = "INSERT INTO core_datastore ( entity_key, entity_value ) VALUES ( ?, ? ) ";
    private static final String SQL_SELECT = "SELECT entity_value FROM core_datastore WHERE entity_key = ? ";
    private static final String SQL_DELETE = "DELETE FROM core_datastore WHERE entity_key = ? ";
    // a table the tests do not write, so that the query never waits for a lock of the test
    private static final String SQL_ANY = "SELECT count(*) FROM core_admin_role ";

    private MockTransactionSynchronizationRegistry _registry;
    private final List<ContainerPool> _listPools = new ArrayList<>( );

    @BeforeEach
    public void setUp( )
    {
        _registry = CDI.current( ).select( MockTransactionSynchronizationRegistry.class ).get( );
        _registry.reset( );
        DAOUtil.setTransactionSynchronizationManagers( List.of( CDI.current( ).select( TransactionSynchronizationManager.class ).get( ) ) );
        delete( );
    }

    @AfterEach
    public void tearDown( )
    {
        // connections left by a failed test are rolled back and given back, so that their locks do not block the next tests
        _listPools.forEach( ContainerPool::releaseLeftConnections );
        _listPools.clear( );
        _registry.reset( );
        DAOUtil.resetTransactionSynchronizationManagers( );
        TransactionManager.clear( );
        delete( );
    }

    /**
     * The DAOUtil of a transaction share one connection, a read sees the uncommitted write of the same transaction, and the connection is given
     * back once after the commit, which keeps the write
     */
    @Test
    public void testOneConnectionPerTransactionCommitted( )
    {
        ContainerPool pool = pool( "managed-jta-test", _registry );
        Plugin plugin = new ManagedPoolPlugin( pool );

        _registry.begin( );
        insert( plugin, "committed" );
        Connection connection = connectionOf( plugin );
        assertEquals( 1, pool.opened( ), "the DAOUtil of the transaction share one connection" );
        assertEquals( "committed", select( plugin ), "a read sees the uncommitted write of the same transaction" );
        assertSame( connection, ContainerPool._lastUsed.get( ) );
        assertEquals( "committed", select( plugin ) );
        assertEquals( 1, pool.opened( ), "one connection for the transaction" );
        assertEquals( 0, pool.released( ), "DAOUtil.free( ) does not give the connection back" );
        _registry.commit( );

        assertEquals( 1, pool.opened( ) );
        assertEquals( List.of( Status.STATUS_COMMITTED ), pool.releaseStatuses( ), "given back once, after the commit" );
        assertEquals( "committed", selectOutsideTransaction( ), "the write is committed" );
    }

    /**
     * After a rollback the connection is given back once and nothing is committed
     */
    @Test
    public void testOneConnectionPerTransactionRolledBack( )
    {
        ContainerPool pool = pool( "managed-jta-test", _registry );
        Plugin plugin = new ManagedPoolPlugin( pool );

        _registry.begin( );
        insert( plugin, "rolledback" );
        connectionOf( plugin );
        assertEquals( 1, pool.opened( ), "the DAOUtil of the transaction share one connection" );
        assertEquals( "rolledback", select( plugin ) );
        _registry.rollback( );

        assertEquals( 1, pool.opened( ) );
        assertEquals( List.of( Status.STATUS_ROLLEDBACK ), pool.releaseStatuses( ), "given back once, after the rollback" );
        assertNull( selectOutsideTransaction( ), "nothing is committed" );
    }

    /**
     * A transaction marked rollback only is rolled back at the commit: the connection is given back once and nothing is committed
     */
    @Test
    public void testRollbackOnly( )
    {
        ContainerPool pool = pool( "managed-jta-test", _registry );
        Plugin plugin = new ManagedPoolPlugin( pool );

        _registry.begin( );
        insert( plugin, "rollbackonly" );
        connectionOf( plugin );
        assertEquals( 1, pool.opened( ), "the DAOUtil of the transaction share one connection" );
        _registry.setRollbackOnly( );
        assertThrows( IllegalStateException.class, _registry::commit );

        assertEquals( 1, pool.opened( ) );
        assertEquals( List.of( Status.STATUS_ROLLEDBACK ), pool.releaseStatuses( ) );
        assertNull( selectOutsideTransaction( ), "nothing is committed" );
    }

    /**
     * Nothing is kept from a transaction to the next one: each has its own connection, given back at its end
     */
    @Test
    public void testNothingKeptBetweenTransactions( )
    {
        ContainerPool pool = pool( "managed-jta-test", _registry );
        Plugin plugin = new ManagedPoolPlugin( pool );

        _registry.begin( );
        Connection first = connectionOf( plugin );
        assertSame( first, connectionOf( plugin ) );
        _registry.commit( );

        _registry.begin( );
        Connection second = connectionOf( plugin );
        assertSame( second, connectionOf( plugin ) );
        _registry.commit( );

        assertNotSame( first, second, "a new transaction gets a new connection" );
        assertEquals( 2, pool.opened( ) );
        assertEquals( 1, pool.releases( first ) );
        assertEquals( 1, pool.releases( second ) );
        assertNull( _registry.getResource( TransactionSynchronizationManager.CONNECTION_RESOURCE_KEY_PREFIX + "managed-jta-test" ) );
    }

    /**
     * A plugin with its own pool gets its own connection in the same transaction, each given back once
     */
    @Test
    public void testOneConnectionPerPool( )
    {
        ContainerPool pool1 = pool( "managed-jta-test", _registry );
        ContainerPool pool2 = pool( "managed-jta-test-2", _registry );
        Plugin plugin1 = new ManagedPoolPlugin( pool1 );
        Plugin plugin2 = new ManagedPoolPlugin( pool2 );

        _registry.begin( );
        Connection connection1 = connectionOf( plugin1 );
        Connection connection2 = connectionOf( plugin2 );
        assertSame( connection1, connectionOf( plugin1 ) );
        assertSame( connection2, connectionOf( plugin2 ) );
        assertNotSame( connection1, connection2 );
        _registry.commit( );

        assertEquals( 1, pool1.opened( ) );
        assertEquals( 1, pool2.opened( ) );
        assertEquals( 1, pool1.releases( connection1 ) );
        assertEquals( 1, pool2.releases( connection2 ) );
    }

    /**
     * Transactions of two threads at the same time have their own connection
     */
    @Test
    public void testOneConnectionPerThread( ) throws Exception
    {
        ContainerPool pool = pool( "managed-jta-test", _registry );
        Plugin plugin = new ManagedPoolPlugin( pool );
        CyclicBarrier barrier = new CyclicBarrier( 2 );
        List<Connection> connections = new CopyOnWriteArrayList<>( );
        List<Throwable> errors = new CopyOnWriteArrayList<>( );
        CountDownLatch done = new CountDownLatch( 2 );

        for ( int i = 0; i < 2; i++ )
        {
            new Thread( ( ) -> {
                try
                {
                    _registry.begin( );
                    Connection connection = connectionOf( plugin );
                    barrier.await( 10, TimeUnit.SECONDS );
                    assertSame( connection, connectionOf( plugin ) );
                    connections.add( connection );
                    barrier.await( 10, TimeUnit.SECONDS );
                    _registry.commit( );
                }
                catch( Throwable e )
                {
                    errors.add( e );
                }
                finally
                {
                    _registry.reset( );
                    done.countDown( );
                }
            } ).start( );
        }
        assertTrue( done.await( 30, TimeUnit.SECONDS ) );

        assertEquals( List.of( ), errors );
        assertEquals( 2, connections.size( ) );
        assertNotSame( connections.get( 0 ), connections.get( 1 ), "each thread has its own connection" );
        assertEquals( 2, pool.opened( ) );
        assertEquals( 1, pool.releases( connections.get( 0 ) ) );
        assertEquals( 1, pool.releases( connections.get( 1 ) ) );
    }

    /**
     * A transaction begun while another one is suspended (REQUIRES_NEW) has its own resources, so its own connection; the suspended transaction
     * finds its connection again when resumed
     */
    @Test
    public void testSuspendedTransaction( ) throws ReflectiveOperationException
    {
        SuspendingRegistry registry = new SuspendingRegistry( );
        TransactionSynchronizationManager tsm = new TransactionSynchronizationManager( );
        Field field = TransactionSynchronizationManager.class.getDeclaredField( "registry" );
        field.setAccessible( true );
        field.set( tsm, registry );
        DAOUtil.setTransactionSynchronizationManagers( List.of( tsm ) );
        ContainerPool pool = pool( "managed-jta-test", registry );
        Plugin plugin = new ManagedPoolPlugin( pool );

        registry.begin( );
        Connection outer = connectionOf( plugin );
        registry.begin( ); // the outer transaction is suspended
        Connection inner = connectionOf( plugin );
        assertSame( inner, connectionOf( plugin ) );
        assertNotSame( outer, inner, "the new transaction has its own connection" );
        registry.complete( Status.STATUS_COMMITTED ); // the outer transaction is resumed
        assertEquals( 1, pool.releases( inner ) );
        assertEquals( 0, pool.releases( outer ) );
        assertSame( outer, connectionOf( plugin ), "the resumed transaction finds its connection" );
        registry.complete( Status.STATUS_COMMITTED );

        assertEquals( 2, pool.opened( ) );
        assertEquals( 1, pool.releases( outer ) );
        assertEquals( 1, pool.releases( inner ) );
    }

    /**
     * A pool that is not managed by the container keeps the Lutece transaction: no connection is bound to the container transaction
     */
    @Test
    public void testLutecePoolKeepsTheLuteceTransaction( )
    {
        _registry.begin( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_ANY ) )
        {
            daoUtil.executeQuery( );
        }
        assertNotNull( TransactionManager.getCurrentTransaction( null ), "a Lutece transaction is begun" );
        assertNull( _registry.getResource( TransactionSynchronizationManager.CONNECTION_RESOURCE_KEY_PREFIX + AppConnectionService.getDefaultConnectionService( ).getPoolName( ) ) );
        _registry.commit( );
        assertNull( TransactionManager.getCurrentTransaction( null ), "the Lutece transaction is committed with the container transaction" );
    }

    private ContainerPool pool( String strPoolName, TransactionSynchronizationRegistry registry )
    {
        ContainerPool pool = new ContainerPool( strPoolName, registry );
        _listPools.add( pool );
        return pool;
    }

    private static void insert( Plugin plugin, String strValue )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, plugin ) )
        {
            daoUtil.setString( 1, KEY );
            daoUtil.setString( 2, strValue );
            daoUtil.executeUpdate( );
        }
    }

    private static String select( Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_SELECT, plugin ) )
        {
            daoUtil.setString( 1, KEY );
            daoUtil.executeQuery( );
            return daoUtil.next( ) ? daoUtil.getString( 1 ) : null;
        }
    }

    private static String selectOutsideTransaction( )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_SELECT ) )
        {
            daoUtil.setString( 1, KEY );
            daoUtil.executeQuery( );
            return daoUtil.next( ) ? daoUtil.getString( 1 ) : null;
        }
    }

    private static void delete( )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE ) )
        {
            daoUtil.setString( 1, KEY );
            daoUtil.executeUpdate( );
        }
    }

    /**
     * Runs a query with a new DAOUtil
     * 
     * @return the connection the DAOUtil used
     */
    private static Connection connectionOf( Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_ANY, plugin ) )
        {
            daoUtil.executeQuery( );
        }
        return ContainerPool._lastUsed.get( );
    }

    /**
     * A pool managed by the container: it gives connections of the test database and, at the release, commits or rolls them back according to
     * the status of the transaction, as the container does
     */
    private static class ContainerPool extends PluginConnectionService
    {
        /** The connection on which the current thread last prepared a statement */
        private static final ThreadLocal<Connection> _lastUsed = new ThreadLocal<>( );
        private final TransactionSynchronizationRegistry _registry;
        private final Map<Connection, Connection> _mapPhysical = Collections.synchronizedMap( new IdentityHashMap<>( ) );
        private final List<Connection> _listOpened = new CopyOnWriteArrayList<>( );
        private final Map<Connection, Integer> _mapReleases = Collections.synchronizedMap( new IdentityHashMap<>( ) );
        private final List<Integer> _listReleaseStatuses = new CopyOnWriteArrayList<>( );

        ContainerPool( String strPoolName, TransactionSynchronizationRegistry registry )
        {
            super( strPoolName );
            _registry = registry;
        }

        @Override
        public String getPoolProvider( )
        {
            return TransactionSynchronizationManager.MANAGED_CONNECTION_POOL_PROVIDER;
        }

        @Override
        public Connection getConnectionOrThrow( ) throws SQLException
        {
            Connection physical = AppConnectionService.getDefaultConnectionService( ).getConnectionOrThrow( );
            Connection [ ] handle = new Connection [ 1 ];
            handle [0] = (Connection) Proxy.newProxyInstance( Connection.class.getClassLoader( ), new Class<?> [ ] {
                    Connection.class
            }, ( proxy, method, args ) -> {
                if ( method.getName( ).startsWith( "prepareStatement" ) )
                {
                    _lastUsed.set( handle [0] );
                }
                try
                {
                    return method.invoke( physical, args );
                }
                catch( InvocationTargetException e )
                {
                    throw e.getCause( );
                }
            } );
            _mapPhysical.put( handle [0], physical );
            _listOpened.add( handle [0] );
            return handle [0];
        }

        @Override
        public void freeConnection( Connection connection )
        {
            int nStatus = _registry.getTransactionStatus( );
            _listReleaseStatuses.add( nStatus );
            _mapReleases.merge( connection, 1, Integer::sum );
            try
            {
                if ( nStatus == Status.STATUS_COMMITTED )
                {
                    connection.commit( );
                }
                else
                {
                    connection.rollback( );
                }
                connection.setAutoCommit( true );
            }
            catch( SQLException e )
            {
                throw new IllegalStateException( e );
            }
            AppConnectionService.getDefaultConnectionService( ).freeConnection( _mapPhysical.get( connection ) );
        }

        /**
         * Rolls back and gives back the connections never given back (left by a failed test)
         */
        void releaseLeftConnections( )
        {
            for ( Connection connection : _listOpened )
            {
                if ( releases( connection ) == 0 )
                {
                    Connection physical = _mapPhysical.get( connection );
                    try
                    {
                        physical.rollback( );
                        physical.setAutoCommit( true );
                    }
                    catch( SQLException e )
                    {
                        // already unusable: given back anyway
                    }
                    AppConnectionService.getDefaultConnectionService( ).freeConnection( physical );
                }
            }
        }

        int opened( )
        {
            return _listOpened.size( );
        }

        int released( )
        {
            return _listReleaseStatuses.size( );
        }

        int releases( Connection connection )
        {
            return _mapReleases.getOrDefault( connection, 0 );
        }

        List<Integer> releaseStatuses( )
        {
            return new ArrayList<>( _listReleaseStatuses );
        }
    }

    private static class ManagedPoolPlugin extends Plugin
    {
        private static final long serialVersionUID = 1L;
        private final transient ContainerPool _pool;

        ManagedPoolPlugin( ContainerPool pool )
        {
            _pool = pool;
            setName( "managed-jta-test" );
        }

        @Override
        public void init( )
        {
            // nothing to initialize
        }

        @Override
        public String getDbPoolName( )
        {
            return _pool.getPoolName( );
        }

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return _pool;
        }
    }

    /**
     * A registry whose begin suspends the transaction in progress, resumed at the completion of the new one, as REQUIRES_NEW does
     */
    private static class SuspendingRegistry implements TransactionSynchronizationRegistry
    {
        private final Deque<Tx> _stack = new ArrayDeque<>( );
        private int _nCompletingStatus = Status.STATUS_NO_TRANSACTION;

        private static class Tx
        {
            private final Map<Object, Object> _resources = new HashMap<>( );
            private final List<Synchronization> _synchronizations = new ArrayList<>( );
        }

        void begin( )
        {
            _stack.push( new Tx( ) );
        }

        void complete( int nStatus )
        {
            Tx tx = _stack.peek( );
            _nCompletingStatus = nStatus;
            tx._synchronizations.forEach( s -> s.afterCompletion( nStatus ) );
            _nCompletingStatus = Status.STATUS_NO_TRANSACTION;
            _stack.pop( );
        }

        @Override
        public Object getTransactionKey( )
        {
            return _stack.peek( );
        }

        @Override
        public void putResource( Object key, Object value )
        {
            _stack.peek( )._resources.put( key, value );
        }

        @Override
        public Object getResource( Object key )
        {
            return _stack.peek( )._resources.get( key );
        }

        @Override
        public void registerInterposedSynchronization( Synchronization sync )
        {
            _stack.peek( )._synchronizations.add( sync );
        }

        @Override
        public int getTransactionStatus( )
        {
            if ( _nCompletingStatus != Status.STATUS_NO_TRANSACTION )
            {
                return _nCompletingStatus;
            }
            return _stack.isEmpty( ) ? Status.STATUS_NO_TRANSACTION : Status.STATUS_ACTIVE;
        }

        @Override
        public void setRollbackOnly( )
        {
            throw new UnsupportedOperationException( );
        }

        @Override
        public boolean getRollbackOnly( )
        {
            return false;
        }
    }
}
