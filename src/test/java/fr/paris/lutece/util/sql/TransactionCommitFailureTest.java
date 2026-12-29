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
package fr.paris.lutece.util.sql;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * A commit refused by the database, or whose connection is lost, reaches the caller
 */
public class TransactionCommitFailureTest extends LuteceTestCase
{
    private static final String PLUGIN_NAME = "junitcommit";
    private static final String LOGGER_SQL = "lutece.debug.sql." + PLUGIN_NAME;

    private final List<String> _listCalls = new ArrayList<>( );
    private final List<String> _listRuns = new ArrayList<>( );
    private final List<Connection> _listFreed = new ArrayList<>( );
    private Exception _commitFailure;
    private SQLException _rollbackFailure;
    private SQLException _closeFailure;
    private Plugin _plugin;

    @BeforeEach
    public void setUp( )
    {
        // the instance of the test is shared by its methods
        _listCalls.clear( );
        _listRuns.clear( );
        _listFreed.clear( );
        _commitFailure = new SQLException( "commit refused by the test", "40001" );
        _rollbackFailure = null;
        _closeFailure = null;
        _plugin = new FailingCommitPlugin( );
        _plugin.setName( PLUGIN_NAME );
    }

    @AfterEach
    public void tearDown( )
    {
        TransactionManager.rollBackEveryTransaction( );
        TransactionManager.clear( );
    }

    @Test
    public void testFailedCommitIsThrown( )
    {
        TransactionManager.beginTransaction( _plugin );
        TransactionManager.runAfterCommit( _plugin, ( ) -> _listRuns.add( "a" ) );
        _listCalls.clear( );

        AppException e = assertThrows( AppException.class, ( ) -> TransactionManager.commitTransaction( _plugin ) );

        assertEquals( "The transaction of the plugin junitcommit could not be committed, its changes are not confirmed", e.getMessage( ) );
        assertSame( _commitFailure, e.getCause( ) );
        assertEquals( List.of( "commit", "rollback", "setAutoCommit" ), _listCalls );
        assertEquals( List.of( ), _listRuns );
        assertNull( TransactionManager.getCurrentTransaction( _plugin ) );
        assertEquals( 1, _listFreed.size( ) );

        // what the caller does then has no effect
        TransactionManager.rollBack( _plugin, e );
        assertEquals( 3, _listCalls.size( ) );
        assertEquals( 1, _listFreed.size( ) );

        // the next transaction is a new one
        _commitFailure = null;
        TransactionManager.beginTransaction( _plugin );
        TransactionManager.runAfterCommit( _plugin, ( ) -> _listRuns.add( "b" ) );
        TransactionManager.commitTransaction( _plugin );
        assertEquals( List.of( "b" ), _listRuns );
        assertEquals( 2, _listFreed.size( ) );
    }

    /**
     * The commit of the code that joined a transaction does nothing: the failure is the one of the outermost commit
     */
    @Test
    public void testNestedTransaction( )
    {
        TransactionManager.beginTransaction( _plugin );
        TransactionManager.beginTransaction( _plugin );
        TransactionManager.commitTransaction( _plugin );
        assertFalse( _listCalls.contains( "commit" ) );

        assertThrows( AppException.class, ( ) -> TransactionManager.commitTransaction( _plugin ) );
        assertNull( TransactionManager.getCurrentTransaction( _plugin ) );
    }

    /**
     * A caller that catches only its own exception does not roll back: nothing stays open for the next transaction of the thread
     */
    @Test
    public void testCallerThatCatchesAnotherException( )
    {
        assertThrows( AppException.class, ( ) -> {
            TransactionManager.beginTransaction( _plugin );
            try
            {
                if ( _plugin == null )
                {
                    throw new IOException( );
                }
                TransactionManager.commitTransaction( _plugin );
            }
            catch( IOException e )
            {
                TransactionManager.rollBack( _plugin );
            }
        } );

        assertFalse( TransactionManager.isTransactionInProgress( _plugin ) );
        assertEquals( 1, _listFreed.size( ) );
    }

    /**
     * A lost connection: the roll back and the close fail too. One line in the log, with the other failures in the exception
     */
    @Test
    public void testLostConnection( )
    {
        _rollbackFailure = new SQLException( "roll back impossible" );
        _closeFailure = new SQLException( "connection closed" );
        Transaction transaction = new Transaction( _plugin );

        try ( LogCapture logSql = new LogCapture( LOGGER_SQL ); LogCapture log = new LogCapture( AppException.class.getName( ) ) )
        {
            AppException e = assertThrows( AppException.class, transaction::commit );
            transaction.rollback( e );

            assertArrayEquals( new Throwable [ ] { _rollbackFailure, _closeFailure }, e.getCause( ).getSuppressed( ) );
            assertEquals( 0, logSql.countWarnOrMore( ) );
            assertEquals( 1, log.countWarnOrMore( ) );
        }

        assertEquals( Transaction.ROLLEDBACK, transaction.getStatus( ) );
        assertEquals( 1, _listFreed.size( ) );
    }

    /**
     * A driver that throws the same exception for the commit and the roll back, or an exception that is not a SQLException
     */
    @Test
    public void testOtherFailures( )
    {
        _rollbackFailure = (SQLException) _commitFailure;
        assertSame( _commitFailure, assertThrows( AppException.class, new Transaction( _plugin )::commit ).getCause( ) );

        _rollbackFailure = null;
        _commitFailure = new IllegalStateException( "failure of the driver" );
        assertSame( _commitFailure, assertThrows( AppException.class, new Transaction( _plugin )::commit ).getCause( ) );
        assertEquals( 2, _listFreed.size( ) );
    }

    /**
     * The commit of a closed transaction is an error in the log, not an exception, and gives nothing to the pool
     */
    @Test
    public void testTransactionAlreadyClosed( )
    {
        _commitFailure = null;
        Transaction transaction = new Transaction( _plugin );
        transaction.commit( );
        assertEquals( Transaction.COMMITTED, transaction.getStatus( ) );

        try ( LogCapture log = new LogCapture( LOGGER_SQL ) )
        {
            transaction.commit( );
            assertEquals( 1, log.messages( Level.ERROR ).size( ) );
            transaction.rollback( );
            assertEquals( 1, log.messages( Level.ERROR ).size( ) );
        }

        assertEquals( 1, _listFreed.size( ) );
        assertFalse( _listFreed.contains( null ) );
    }

    /**
     * A plugin whose connections can fail
     */
    private class FailingCommitPlugin extends Plugin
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
            return PLUGIN_NAME;
        }

        @Override
        public PluginConnectionService getConnectionService( )
        {
            return new PluginConnectionService( PLUGIN_NAME )
            {
                @Override
                public String getPoolProvider( )
                {
                    return "junit";
                }

                @Override
                public Connection getConnection( )
                {
                    return newConnection( );
                }

                @Override
                public void freeConnection( Connection connection )
                {
                    _listFreed.add( connection );
                }
            };
        }
    }

    private Connection newConnection( )
    {
        return (Connection) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                Connection.class
        }, ( proxy, method, args ) -> {
            _listCalls.add( method.getName( ) );
            switch( method.getName( ) )
            {
                case "getAutoCommit":
                    return true;
                case "commit":
                    throwIfSet( _commitFailure );
                    return null;
                case "rollback":
                    throwIfSet( _rollbackFailure );
                    return null;
                case "setAutoCommit":
                    throwIfSet( Boolean.TRUE.equals( args [0] ) ? _closeFailure : null );
                    return null;
                case "equals":
                    return proxy == args [0];
                case "hashCode":
                    return System.identityHashCode( proxy );
                default:
                    return null;
            }
        } );
    }

    private static void throwIfSet( Exception e ) throws Exception
    {
        if ( e != null )
        {
            throw e;
        }
    }
}
