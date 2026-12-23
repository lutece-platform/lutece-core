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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

/**
 * {@link TransactionManager#runAfterCommit(Plugin, Runnable)}: Lutece transactions and transactions managed by the container (JTA)
 */
public class TransactionManagerRunAfterCommitTest extends LuteceTestCase
{
    private final List<String> _listRuns = new ArrayList<>( );
    private final List<Synchronization> _listSynchronizations = new ArrayList<>( );
    private int _nStatus = Status.STATUS_NO_TRANSACTION;

    @BeforeEach
    public void setManagedTransactionSupport( ) throws Exception
    {
        // the instance of the test is shared by its methods
        _listRuns.clear( );
        _listSynchronizations.clear( );
        _nStatus = Status.STATUS_NO_TRANSACTION;

        TransactionSynchronizationManager manager = new TransactionSynchronizationManager( );
        Field field = TransactionSynchronizationManager.class.getDeclaredField( "registry" );
        field.setAccessible( true );
        field.set( manager, Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                TransactionSynchronizationRegistry.class
        }, ( proxy, method, args ) -> {
            switch( method.getName( ) )
            {
                case "getTransactionStatus":
                    return _nStatus;
                case "registerInterposedSynchronization":
                    _listSynchronizations.add( (Synchronization) args [0] );
                    return null;
                default:
                    throw new UnsupportedOperationException( method.getName( ) );
            }
        } ) );
        DAOUtil.setTransactionSynchronizationManagers( List.of( manager ) );
    }

    @AfterEach
    public void tearDown( )
    {
        TransactionManager.rollBackEveryTransaction( );
        TransactionManager.clear( );
        DAOUtil.resetTransactionSynchronizationManagers( );
    }

    @Test
    public void testRunAtOnceWithoutTransaction( )
    {
        TransactionManager.runAfterCommit( null, ( ) -> _listRuns.add( "a" ) );
        assertEquals( List.of( "a" ), _listRuns );
    }

    @Test
    public void testRunOnceAfterTheOutermostCommit( )
    {
        TransactionManager.beginTransaction( null );
        TransactionManager.runAfterCommit( null, ( ) -> _listRuns.add( "a" ) );
        TransactionManager.beginTransaction( null );
        TransactionManager.runAfterCommit( null, ( ) -> _listRuns.add( "b" ) );
        TransactionManager.commitTransaction( null );
        assertEquals( List.of( ), _listRuns );
        TransactionManager.commitTransaction( null );
        assertEquals( List.of( "a", "b" ), _listRuns );

        TransactionManager.beginTransaction( null );
        TransactionManager.commitTransaction( null );
        assertEquals( List.of( "a", "b" ), _listRuns );
    }

    @Test
    public void testDroppedByARollBack( )
    {
        TransactionManager.beginTransaction( null );
        TransactionManager.runAfterCommit( null, ( ) -> _listRuns.add( "a" ) );
        TransactionManager.rollBack( null );
        TransactionManager.beginTransaction( null );
        TransactionManager.commitTransaction( null );
        assertEquals( List.of( ), _listRuns );
    }

    /**
     * A failing action neither prevents the next one nor reaches the caller of the commit. An action can open its own transaction.
     */
    @Test
    public void testFailingActionIsIgnored( )
    {
        TransactionManager.beginTransaction( null );
        TransactionManager.runAfterCommit( null, ( ) -> {
            throw new IllegalStateException( "expected by the test" );
        } );
        TransactionManager.runAfterCommit( null, ( ) -> {
            TransactionManager.beginTransaction( null );
            TransactionManager.commitTransaction( null );
            _listRuns.add( "b" );
        } );
        TransactionManager.commitTransaction( null );
        assertEquals( List.of( "b" ), _listRuns );
    }

    /**
     * On a pool managed by the container the action waits for the commit of the managed transaction, not for the one of the code that joined it
     */
    @Test
    public void testManagedTransactionCommitted( )
    {
        registerInManagedTransaction( );
        assertEquals( List.of( ), _listRuns );
        complete( Status.STATUS_COMMITTED );
        assertEquals( List.of( "a" ), _listRuns );
    }

    @Test
    public void testManagedTransactionRolledBack( )
    {
        registerInManagedTransaction( );
        complete( Status.STATUS_ROLLEDBACK );
        assertEquals( List.of( ), _listRuns );
    }

    private void registerInManagedTransaction( )
    {
        Plugin plugin = new ManagedPoolPlugin( );
        _nStatus = Status.STATUS_ACTIVE;
        TransactionManager.beginTransaction( plugin );
        TransactionManager.runAfterCommit( plugin, ( ) -> _listRuns.add( "a" ) );
        TransactionManager.commitTransaction( plugin );
    }

    private void complete( int nStatus )
    {
        _listSynchronizations.forEach( Synchronization::beforeCompletion );
        assertEquals( List.of( ), _listRuns );
        _nStatus = nStatus;
        _listSynchronizations.forEach( synchronization -> synchronization.afterCompletion( nStatus ) );
    }

    /**
     * A plugin whose pool is managed by the container
     */
    private static class ManagedPoolPlugin extends Plugin
    {
        private static final long serialVersionUID = 1L;

        @Override
        public void init( )
        {
            // nothing to initialize
        }

        @Override
        public String getDbPoolName( )
        {
            return "managed-test";
        }

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return new PluginConnectionService( "managed-test" )
            {
                @Override
                public String getPoolProvider( )
                {
                    return TransactionSynchronizationManager.MANAGED_CONNECTION_POOL_PROVIDER;
                }
            };
        }
    }
}
