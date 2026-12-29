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

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * Class to manage transactions
 */
public final class TransactionManager
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String DEFAULT_POOL_NAME = "portal";
    private static ThreadLocal<Map<String, MultiPluginTransaction>> _tlTransactions = new ThreadLocal<>( );
    // Number of begin calls per pool joined to a transaction managed by the container (JTA)
    private static ThreadLocal<Map<String, Integer>> _tlJoinedTransactions = new ThreadLocal<>( );

    /**
     * Default constructor
     */
    private TransactionManager( )
    {
        // Do nothing
    }

    /**
     * Begin a transaction for the current thread using the pool of a specific plugin with the default transaction isolation. The default transaction isolation
     * is {@link Connection#TRANSACTION_READ_COMMITTED }.<br>
     * Note that only one transaction may be active at a time by pool for each thread.
     * 
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     */
    public static void beginTransaction( Plugin plugin )
    {
        beginTransaction( plugin, Connection.TRANSACTION_READ_COMMITTED );
    }

    /**
     * Begin a transaction for the current thread using the pool of a specific plugin
     * 
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @param nTransactionIsolation
     *            The transaction isolation. View {@link Connection#setTransactionIsolation(int) } to view the different available transaction isolations.
     */
    public static void beginTransaction( Plugin plugin, int nTransactionIsolation )
    {
        if ( joinManagedTransaction( plugin ) )
        {
            return;
        }

        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get( );
        MultiPluginTransaction transaction = null;

        if ( mapTransactions == null )
        {
            mapTransactions = new HashMap<>( );
            _tlTransactions.set( mapTransactions );
        }
        else
        {
            transaction = mapTransactions.get( getPluginPool( plugin ) );
        }

        if ( ( transaction == null ) || ( transaction.getNbTransactionsOpened( ) <= 0 ) )
        {
            transaction = new MultiPluginTransaction( plugin );

            try
            {
                transaction.getConnection( ).setTransactionIsolation( nTransactionIsolation );
            }
            catch( SQLException e )
            {
                LOGGER.error( "The isolation level {} of a transaction cannot be set, the one of the pool is used", nTransactionIsolation, e );
            }

            mapTransactions.put( getPluginPool( plugin ), transaction );
        }
        else
        {
            // A transaction has already been opened for this pool,
            // so we save that information to prevent the next call to the commit method to close the transaction.
            transaction.incrementNbTransactionsOpened( );
        }
    }

    /**
     * Get the current transaction for the pool of a given plugin.
     * 
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @return The transaction, or null if no transaction is currently running.
     */
    public static MultiPluginTransaction getCurrentTransaction( Plugin plugin )
    {
        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get( );

        if ( mapTransactions != null )
        {
            return mapTransactions.get( getPluginPool( plugin ) );
        }

        return null;
    }

    /**
     * Whether the current thread already runs inside a transaction of a caller on the pool of a given plugin: a Lutece transaction begun on this pool, a
     * transaction managed by the container (JTA, including a CDI {@code @Transactional} method) joined by this pool, or any managed transaction in progress on
     * the thread, active or marked rollback only (the connections of the pool are then enlisted in it or synchronized with it by {@link DAOUtil}). Code that
     * wants to commit on its own checks this before beginning a transaction: inside a transaction of a caller, its commit would only join that transaction.
     *
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @return true if a transaction of a caller is in progress
     * @since 8.1.0
     */
    public static boolean isTransactionInProgress( Plugin plugin )
    {
        MultiPluginTransaction transaction = getCurrentTransaction( plugin );

        if ( ( transaction != null ) && ( transaction.getNbTransactionsOpened( ) > 0 ) )
        {
            return true;
        }

        Map<String, Integer> mapJoined = _tlJoinedTransactions.get( );

        if ( ( mapJoined != null ) && mapJoined.containsKey( getPluginPool( plugin ) ) )
        {
            return true;
        }

        return DAOUtil.getTransactionSynchronizationManagers( ).stream( ).anyMatch( ITransactionSynchronizationManager::isTransactionInProgress );
    }

    /**
     * Commit the transaction associated to the pool of a given plugin. When the database refuses the commit, the transaction is rolled back and ended, its
     * after commit actions are dropped and an exception already written in the log is thrown. A {@link #rollBack(Plugin)} by the caller has then no effect.
     * 
     * @param plugin
     *            The plugin associated to the pool to commit the transaction of, or null to use the default pool.
     * @throws fr.paris.lutece.portal.service.util.AppException
     *             if the commit failed
     */
    public static void commitTransaction( Plugin plugin )
    {
        if ( leaveManagedTransaction( plugin, false ) )
        {
            return;
        }

        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get( );

        if ( mapTransactions != null )
        {
            String strPoolName = getPluginPool( plugin );
            MultiPluginTransaction transaction = mapTransactions.get( strPoolName );

            if ( transaction != null )
            {
                // If the number of transactions opened is 1 or less, then we commit the transaction
                if ( transaction.getNbTransactionsOpened( ) <= 1 )
                {
                    try
                    {
                        transaction.commit( );
                    }
                    finally
                    {
                        // also after a failed commit: the next transaction of the thread must not join this one, which is closed
                        mapTransactions.remove( strPoolName );
                    }

                    transaction.runAfterCommitActions( );
                }
                else
                {
                    // Otherwise, we decrement the number
                    transaction.decrementNbTransactionsOpened( );
                }
            }
        }
    }

    /**
     * Runs an action once the data written by the caller on the pool of a given plugin is committed: after the commit of the transaction in progress, a Lutece
     * transaction (the outermost one) or a transaction managed by the container (JTA), or at once when there is none. The action is dropped if the transaction
     * is rolled back. It must not throw: an exception is logged and ignored, as the data is already committed.
     * 
     * @param plugin
     *            The plugin associated to the pool of the transaction, or null to use the default pool.
     * @param action
     *            The action to run
     * @since 8.1.1
     */
    public static void runAfterCommit( Plugin plugin, Runnable action )
    {
        MultiPluginTransaction transaction = getCurrentTransaction( plugin );

        if ( ( transaction != null ) && ( transaction.getNbTransactionsOpened( ) > 0 ) )
        {
            transaction.addAfterCommitAction( action );
            return;
        }

        if ( isManagedTransactionActive( plugin )
                && DAOUtil.getTransactionSynchronizationManagers( ).stream( ).anyMatch( manager -> manager.runAfterCommit( ( ) -> runAction( action ) ) ) )
        {
            return;
        }

        action.run( );
    }

    /**
     * Runs an action after a commit: its failure is logged, it must not reach the caller of the commit
     * 
     * @param action
     *            The action to run
     */
    static void runAction( Runnable action )
    {
        try
        {
            action.run( );
        }
        catch( RuntimeException e )
        {
            LOGGER.error( "Error running an action after the commit of a transaction", e );
        }
    }

    /**
     * Roll back a transaction associated to the pool of a given plugin. Note that any plugin can roll a transaction back.
     * 
     * @param plugin
     *            The plugin associated to the pool to roll back the transaction of, or null to use the default pool.
     */
    public static void rollBack( Plugin plugin )
    {
        rollBack( plugin, null );
    }

    /**
     * Roll back a transaction associated to the pool of a given plugin with an exception.
     * 
     * @param plugin
     *            The plugin associated to the pool to roll back the transaction of, or null to use the default pool.
     * @param e
     *            The exception to associates with the roll back.
     */
    public static void rollBack( Plugin plugin, Exception e )
    {
        if ( leaveManagedTransaction( plugin, true ) )
        {
            return;
        }

        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get( );

        if ( mapTransactions != null )
        {
            String strPoolName = getPluginPool( plugin );
            MultiPluginTransaction transaction = mapTransactions.get( strPoolName );

            // We roll back the transaction, no matter how much transactions has been opened.
            if ( transaction != null )
            {
                transaction.rollback( e );
                mapTransactions.remove( strPoolName );
            }
        }
    }

    /**
     * Roll back every transactions opened by the current thread. This method attempt to prevent connection leak.
     */
    public static void rollBackEveryTransaction( )
    {
        rollBackEveryTransaction( null );
    }

    /**
     * Roll back every transactions opened by the current thread. This method attempt to prevent connection leak.
     * 
     * @param e
     *            The exception that occurs and that may have prevent transaction from being properly closed (committed or roll backed)
     */
    public static void rollBackEveryTransaction( Throwable e )
    {
        Map<String, Integer> mapJoined = _tlJoinedTransactions.get( );
        if ( ( mapJoined != null ) && !mapJoined.isEmpty( ) )
        {
            mapJoined.clear( );
            setManagedTransactionRollbackOnly( );
        }

        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get( );

        if ( ( mapTransactions != null ) && ( mapTransactions.size( ) > 0 ) )
        {
            for ( MultiPluginTransaction transaction : mapTransactions.values( ) )
            {
                transaction.rollback( null );
            }

            mapTransactions.clear( );
        }
    }
    /**
     * Log all uncommitted transactions in the current thread with detailed information,
     * rollback them automatically to prevent data inconsistencies, and clear the ThreadLocal.
     * 
     * <p>This method should be called at the end of a request in a servlet filter to detect
     * transactions that were started but not properly committed.</p>
     */
    public static void logAndRollbackUncommittedTransactions() {
        Map<String, MultiPluginTransaction> mapTransactions = _tlTransactions.get();

        if (mapTransactions != null && !mapTransactions.isEmpty()) {
            for (Map.Entry<String, MultiPluginTransaction> entry : mapTransactions.entrySet()) {
                String poolName = entry.getKey();
                MultiPluginTransaction transaction = entry.getValue();
                int nbOpen = transaction.getNbTransactionsOpened();
                LOGGER.error(
                        "TransactionManager detected uncommitted transactions in the current thread.\n" +
                        "Pool/Plugin: " + poolName + "\n" +
                        "Number of open transactions: " + nbOpen + "\n" +
                        "All active transactions have been rolled back automatically to prevent data inconsistency.\n" +
                        "Please check the service code to ensure that commitTransaction() is called for every beginTransaction()."
                    );

                // Rollback the transaction
                transaction.rollback(null);
            }

            // Clear the map
            mapTransactions.clear();
        }

        // Remove the ThreadLocal reference
        clear();
    }
    /**
     * Clear the ThreadLocal context associated with the current thread.
     *
     * <p>This method removes the internal ThreadLocal Map that stores
     * the active transactions for the current thread. It MUST be called
     * at the end of each request in a web application environment 
     * (typically in a servlet filter, inside a {@code finally} block).</p>
     *
     * <p>Failing to call this method may cause serious issues, including:</p>
     * <ul>
     *   <li><b>Memory leaks</b> due to ThreadLocal values remaining attached
     *       to threads from the servlet container thread pool.</li>
     *   <li><b>Cross-request contamination</b>, where transactions or 
     *       transaction states from a previous request persist and interfere 
     *       with the logic of subsequent requests handled by the same thread.</li>
     *   <li><b>Incorrect behavior in multi-instance or multi-tenant deployments</b>,
     *       since ThreadLocal content may belong to a different instance.</li>
     * </ul>
     *
     * <p>This method does NOT attempt to commit or roll back any open
     * transactions. It simply clears the ThreadLocal reference. Therefore,
     * it should be used only after explicitly calling 
     * {@link #commitTransaction(Plugin)} or {@link #rollBackEveryTransaction(Throwable)} 
     * depending on the request outcome.</p>
     *
     * <p>Typical usage inside a filter:</p>
     *
     * <pre>
     * try {
     *     chain.doFilter(request, response);
     * } catch (Exception e) {
     *     TransactionManager.rollBackEveryTransaction(e);
     *     throw e;
     * } finally {
     *     TransactionManager.clear();
     * }
     * </pre>
     *
     * @since 8.0.0
     */
    public static void clear() {
        _tlTransactions.remove();
        _tlJoinedTransactions.remove( );
    }

    /**
     * Joins the transaction managed by the container (JTA) instead of opening a Lutece transaction, when the pool of the plugin is
     * managed by the container and such a transaction is active: its connection is enlisted in that transaction, so a local commit,
     * roll back or auto-commit change is refused (DSRA9250E) and the caller of the managed transaction owns its outcome. A nested
     * begin on a pool already joined is counted, as for a Lutece transaction.
     *
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @return true if the begin joined the managed transaction
     */
    private static boolean joinManagedTransaction( Plugin plugin )
    {
        String strPoolName = getPluginPool( plugin );
        Map<String, Integer> mapJoined = _tlJoinedTransactions.get( );

        if ( ( mapJoined != null ) && mapJoined.containsKey( strPoolName ) )
        {
            mapJoined.merge( strPoolName, 1, Integer::sum );
            return true;
        }

        MultiPluginTransaction transaction = getCurrentTransaction( plugin );
        if ( ( ( transaction != null ) && ( transaction.getNbTransactionsOpened( ) > 0 ) ) || !isManagedTransactionActive( plugin ) )
        {
            return false;
        }

        if ( mapJoined == null )
        {
            mapJoined = new HashMap<>( );
            _tlJoinedTransactions.set( mapJoined );
        }
        mapJoined.put( strPoolName, 1 );
        return true;
    }

    /**
     * Ends a begin that joined the managed transaction: a commit only counts it down, a roll back marks the managed transaction
     * rollback only, so that the caller cannot commit what the joined code wanted to cancel.
     *
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @param bRollBack
     *            true for a roll back
     * @return true if the pool had joined the managed transaction
     */
    private static boolean leaveManagedTransaction( Plugin plugin, boolean bRollBack )
    {
        Map<String, Integer> mapJoined = _tlJoinedTransactions.get( );
        String strPoolName = getPluginPool( plugin );

        if ( ( mapJoined == null ) || !mapJoined.containsKey( strPoolName ) )
        {
            return false;
        }

        if ( bRollBack )
        {
            mapJoined.remove( strPoolName );
            setManagedTransactionRollbackOnly( );
        }
        else if ( mapJoined.merge( strPoolName, -1, Integer::sum ) <= 0 )
        {
            mapJoined.remove( strPoolName );
        }
        return true;
    }

    /**
     * Whether the pool of the plugin is managed by the container and a managed transaction is active on the current thread
     *
     * @param plugin
     *            The plugin to use the pool of, or null to use the default pool.
     * @return true if the code must join the managed transaction
     */
    private static boolean isManagedTransactionActive( Plugin plugin )
    {
        PluginConnectionService connectionService = ( plugin != null ) ? plugin.getConnectionService( ) : AppConnectionService.getDefaultConnectionService( );

        if ( ( connectionService == null )
                || !TransactionSynchronizationManager.MANAGED_CONNECTION_POOL_PROVIDER.equals( connectionService.getPoolProvider( ) ) )
        {
            return false;
        }

        return DAOUtil.getTransactionSynchronizationManagers( ).stream( ).anyMatch( ITransactionSynchronizationManager::isSynchronizationActive );
    }

    /**
     * Marks the active managed transactions rollback only
     */
    private static void setManagedTransactionRollbackOnly( )
    {
        DAOUtil.getTransactionSynchronizationManagers( ).forEach( ITransactionSynchronizationManager::setRollbackOnly );
    }
    /**
     * Get the name of the pool of a given plugin
     * 
     * @param plugin
     *            The plugin to get the name of the pool, or null to get the name of the default pool.
     * @return The name of the pool
     */
    private static String getPluginPool( Plugin plugin )
    {
        return ( plugin != null ) ? plugin.getDbPoolName( ) : DEFAULT_POOL_NAME;
    }
}
