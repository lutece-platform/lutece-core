package fr.paris.lutece.util.sql;

import java.sql.SQLException;

public interface ITransactionSynchronizationManager
{

    /**
     * Determines if a managed transaction is currently active
     * 
     * @return The synchronization availability
     */
    boolean isSynchronizationActive( );

    /**
     * Determines if the current thread runs inside a managed transaction, whatever its status: active, but also marked rollback only or completing.
     * Code that must commit on its own (and not join the transaction of its caller) checks this one rather than {@link #isSynchronizationActive()}.
     *
     * @return true if a managed transaction is associated with the current thread
     * @since 8.1.0
     */
    default boolean isTransactionInProgress( )
    {
        return isSynchronizationActive( );
    }

    /**
     * Registers a synchronization to the current managed transaction
     * 
     * @param context
     *            The synchronization context
     */
    public TransactionSynchronizationContext registerSynchronization(TransactionSynchronizationContext context) throws SQLException;

    /**
     * Marks the current managed transaction so that its only possible outcome is a roll back
     */
    default void setRollbackOnly( )
    {
        // no managed transaction support by default
    }

    /**
     * Runs an action after the commit of the current managed transaction. The action is dropped if the transaction is rolled back.
     * 
     * @param action
     *            The action to run
     * @return true if the action is registered, false if there is no active managed transaction: the action is not run
     * @since 8.1.1
     */
    default boolean runAfterCommit( Runnable action )
    {
        // no managed transaction support by default
        return false;
    }

}
