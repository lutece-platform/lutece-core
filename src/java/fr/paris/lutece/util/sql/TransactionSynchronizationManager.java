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

import fr.paris.lutece.portal.service.plugin.Plugin;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

@ApplicationScoped
public class TransactionSynchronizationManager implements ITransactionSynchronizationManager
{

    static final String MANAGED_CONNECTION_POOL_PROVIDER = "Managed";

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
            Connection connection = context.getConnectionService( ).getConnection( );
            connection.setAutoCommit( false );
            context.complete( connection, false );
        }
        else
        {
            registerSynchronization( context.getPlugin( ) );
            context.complete( null, true );
        }
        return context;
    }

}
