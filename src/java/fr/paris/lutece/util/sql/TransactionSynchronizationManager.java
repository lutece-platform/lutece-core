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

import java.sql.Connection;
import java.sql.SQLException;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

@ApplicationScoped
public class TransactionSynchronizationManager implements ITransactionSynchronizationManager
{
    private static final Logger LOGGER = LogManager.getLogger( );

    static final String MANAGED_CONNECTION_POOL_PROVIDER = "Managed";

    /** Prefix of the key of the connection of a pool, kept as a resource of the container transaction */
    static final String CONNECTION_RESOURCE_KEY_PREFIX = TransactionSynchronizationManager.class.getName( ) + ".connection.";

    @Resource
    private TransactionSynchronizationRegistry registry;

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isSynchronizationActive( )
    {
        return null != registry && Status.STATUS_ACTIVE == registry.getTransactionStatus( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTransactionInProgress( )
    {
        return null != registry && Status.STATUS_NO_TRANSACTION != registry.getTransactionStatus( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void setRollbackOnly( )
    {
        if ( isSynchronizationActive( ) )
        {
            registry.setRollbackOnly( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean runAfterCommit( Runnable action )
    {
        if ( !isSynchronizationActive( ) )
        {
            return false;
        }

        registry.registerInterposedSynchronization( new Synchronization( )
        {
            @Override
            public void beforeCompletion( )
            {
                // nothing to do before the commit
            }

            @Override
            public void afterCompletion( int nStatus )
            {
                if ( Status.STATUS_COMMITTED == nStatus )
                {
                    action.run( );
                }
            }
        } );

        return true;
    }

    /**
     * Registers a TransactionSynchronization object to the current managed transaction
     * 
     * @param plugin
     *            The plugin
     */
    private void registerSynchronization( Plugin plugin )
    {
        if ( null != registry && Status.STATUS_ACTIVE == registry.getTransactionStatus( ) )
        {
            if ( null == TransactionManager.getCurrentTransaction( plugin ) )
            {
                TransactionManager.beginTransaction( plugin );
            }
            registry.registerInterposedSynchronization( new TransactionSynchronization( plugin ) );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TransactionSynchronizationContext registerSynchronization( TransactionSynchronizationContext context ) throws SQLException
    {
        // In case of managed connection by the container
        if ( MANAGED_CONNECTION_POOL_PROVIDER.equals( context.getConnectionService( ).getPoolProvider( ) ) )
        {
            context.complete( getTransactionConnection( context.getConnectionService( ) ), false );
        }
        else
        {
            registerSynchronization( context.getPlugin( ) );
            context.complete( null, true );
        }
        return context;
    }

    /**
     * Gets the connection of a pool managed by the container for the current container transaction. The first call of a transaction for a pool
     * obtains the connection and keeps it as a resource of the transaction: every DAOUtil of the transaction on this pool uses it, so it sees
     * the uncommitted writes of the previous ones and the transaction holds one connection per pool, even when the server does not share the
     * connections (enableSharingForDirectLookups="false" on Open Liberty). The connection is not closed by DAOUtil.free( ) but once, after the
     * completion of the transaction (commit or rollback). A suspended transaction (REQUIRES_NEW) has its own resources, so its own connection.
     * 
     * @param connectionService
     *            the connection service of the pool
     * @return the connection of the pool for the current transaction
     * @throws SQLException
     *             the error of the pool when no connection could be obtained, or the error of setAutoCommit
     */
    private Connection getTransactionConnection( PluginConnectionService connectionService ) throws SQLException
    {
        if ( null == registry )
        {
            throw new IllegalStateException( "No TransactionSynchronizationRegistry: a connection cannot be bound to the container transaction" );
        }
        String strKey = CONNECTION_RESOURCE_KEY_PREFIX + connectionService.getPoolName( );
        Connection connection = (Connection) registry.getResource( strKey );
        if ( connection != null )
        {
            return connection;
        }

        // a failure of the pool is thrown with its cause, never turned into a null connection
        connection = connectionService.getConnectionOrThrow( );
        try
        {
            connection.setAutoCommit( false );
            registry.registerInterposedSynchronization( new ConnectionRelease( connectionService, connection ) );
        }
        catch( SQLException | RuntimeException e )
        {
            connectionService.freeConnection( connection );
            throw e;
        }
        registry.putResource( strKey, connection );

        return connection;
    }

    /**
     * Gives back the connection of a pool to the pool once the container transaction is completed, committed or rolled back
     */
    private static final class ConnectionRelease implements Synchronization
    {
        private final PluginConnectionService _connectionService;
        private final Connection _connection;

        ConnectionRelease( PluginConnectionService connectionService, Connection connection )
        {
            _connectionService = connectionService;
            _connection = connection;
        }

        @Override
        public void beforeCompletion( )
        {
            // the container commits the connection: nothing to do before
        }

        @Override
        public void afterCompletion( int nStatus )
        {
            try
            {
                _connectionService.freeConnection( _connection );
            }
            catch( RuntimeException e )
            {
                LOGGER.error( "The connection of the pool {} could not be given back after the transaction", _connectionService.getPoolName( ),
                        e );
            }
        }
    }

}
