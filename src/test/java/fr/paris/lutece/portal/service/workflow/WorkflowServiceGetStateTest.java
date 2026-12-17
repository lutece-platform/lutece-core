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
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNERS OR CONTRIBUTORS BE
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
package fr.paris.lutece.portal.service.workflow;


import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.workflowcore.business.action.Action;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceWorkflow;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.business.workflow.Workflow;
import fr.paris.lutece.plugins.workflowcore.service.action.IActionService;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceWorkflowService;
import fr.paris.lutece.plugins.workflowcore.service.state.IStateService;
import fr.paris.lutece.plugins.workflowcore.service.workflow.IWorkflowService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.DAOUtil;
import fr.paris.lutece.util.sql.TransactionManager;

/**
 * Creation of the initial state of a resource by {@link WorkflowService#getState(int, String, int, Integer, Locale)} when an automatic reflexive action
 * of this state fails: the state is committed before the actions run, so the failure of an action no longer leaves the resource without any state.
 * <p>
 * The services of the workflow are fakes that write in {@code core_datastore} through {@link DAOUtil}, so the rows follow the Lutece transactions of the
 * test database exactly as the rows of {@code workflow_resource_workflow} and of the tasks do.
 * </p>
 */
public class WorkflowServiceGetStateTest extends LuteceTestCase
{
    private static final String RESOURCE_TYPE = "WORKFLOW_GET_STATE_TEST";
    private static final int ID_RESOURCE = 42;
    private static final int ID_WORKFLOW = 7;
    private static final int ID_INITIAL_STATE = 70;
    private static final String KEY_PREFIX = "workflow.getstate.test.";
    private static final String KEY_STATE = KEY_PREFIX + "state";
    private static final String KEY_ACTION = KEY_PREFIX + "action.";

    private final List<Integer> _listActionsRun = new ArrayList<>( );

    @BeforeEach
    public void cleanBefore( )
    {
        deleteKeys( );
        _listActionsRun.clear( );
    }

    @AfterEach
    public void cleanAfter( )
    {
        TransactionManager.rollBackEveryTransaction( );
        deleteKeys( );
    }

    /**
     * A reflexive action of the initial state fails: the initial state is kept, the actions committed before stay, the failing action is rolled back, the
     * actions after it are not run, and no exception reaches the caller.
     */
    @Test
    public void testFailingReflexiveActionKeepsInitialState( )
    {
        State state;
        List<String> listErrors;

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            state = WorkflowService.getStateInOwnTransactions( workflowService( Set.of( 2 ) ), stateService( ), resourceWorkflowService( CreateMode.NORMAL ),
                    actionService( 1, 2, 3, 4 ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, 1, Locale.FRENCH );
            listErrors = new ArrayList<>( capture.getErrors( ) );
        }

        Assertions.assertNotNull( state, "The initial state must be returned" );
        Assertions.assertEquals( ID_INITIAL_STATE, state.getId( ) );
        Assertions.assertNull( TransactionManager.getCurrentTransaction( null ), "No transaction must be left open" );
        Assertions.assertNotNull( readKey( KEY_STATE ), "The initial state must be committed despite the failure of a reflexive action" );
        Assertions.assertNotNull( readKey( KEY_ACTION + 1 ), "The reflexive action committed before the failure must be kept" );
        Assertions.assertNull( readKey( KEY_ACTION + 2 ), "The work of the failing reflexive action must be rolled back" );
        Assertions.assertEquals( List.of( 1, 2 ), _listActionsRun, "The reflexive actions after the failing one must not run" );

        // One ERROR, usable alone
        Assertions.assertEquals( 1, listErrors.size( ), "One ERROR must be logged: " + listErrors );
        String strError = listErrors.get( 0 );
        Assertions.assertTrue( strError.contains( "Automatic reflexive action 2 (action 2) of the initial state 70 (Initial)" ), strError );
        Assertions.assertTrue( strError.contains( "on the resource " + RESOURCE_TYPE + " " + ID_RESOURCE + " (workflow 7, external parent 1)" ), strError );
        Assertions.assertTrue( strError.contains( "Reflexive actions not run: 3 (action 3), 4 (action 4)." ), strError );
        Assertions.assertTrue( strError.contains( "Cause: java.lang.IllegalStateException: Task of the action 2 failed" ), strError );
    }

    /**
     * The message of the last reflexive action failing says that no action is left
     */
    @Test
    public void testFailureMessageOfTheLastAction( )
    {
        Action action = new Action( );
        action.setId( 9 );
        action.setName( "notify" );

        String strMessage = WorkflowService.getReflexiveActionFailureMessage( action, initialState( ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, null,
                List.of( ), new AppException( "SMTP down" ) );

        Assertions.assertTrue( strMessage.contains( "Automatic reflexive action 9 (notify) of the initial state 70 (Initial)" ), strMessage );
        Assertions.assertTrue( strMessage.contains( "(workflow 7, external parent null)" ), strMessage );
        Assertions.assertTrue( strMessage.contains( "Reflexive actions not run: none." ), strMessage );
        Assertions.assertTrue( strMessage.contains( "Cause: " + AppException.class.getName( ) + ": SMTP down" ), strMessage );
    }

    /**
     * Another thread creates the state of the resource between the read and the insert: the duplicate key is not thrown, the state created by the other
     * thread is returned and no reflexive action runs here (the other thread runs them).
     */
    @Test
    public void testStateCreatedConcurrentlyIsReturned( )
    {
        State state = WorkflowService.getStateInOwnTransactions( workflowService( Set.of( ) ), stateService( ), resourceWorkflowService( CreateMode.CONCURRENT ),
                actionService( 1 ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, 1, Locale.FRENCH );

        Assertions.assertNotNull( state, "The state created by the other thread must be returned" );
        Assertions.assertEquals( ID_INITIAL_STATE, state.getId( ) );
        Assertions.assertNull( TransactionManager.getCurrentTransaction( null ), "No transaction must be left open" );
        Assertions.assertTrue( _listActionsRun.isEmpty( ), "The reflexive actions are run by the thread that created the state" );
    }

    /**
     * Any other failure of the creation of the state is thrown, and nothing is committed
     */
    @Test
    public void testOtherCreationFailureThrown( )
    {
        Assertions.assertThrows( AppException.class,
                ( ) -> WorkflowService.getStateInOwnTransactions( workflowService( Set.of( ) ), stateService( ), resourceWorkflowService( CreateMode.FAILING ),
                        actionService( 1 ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, 1, Locale.FRENCH ) );

        Assertions.assertNull( TransactionManager.getCurrentTransaction( null ), "No transaction must be left open" );
        Assertions.assertNull( readKey( KEY_STATE ), "The failed creation must be rolled back" );
        Assertions.assertTrue( _listActionsRun.isEmpty( ) );
    }

    /**
     * Only the integrity constraint violations (SQLSTATE class 23), wrapped or not, are recognized
     */
    @Test
    public void testIsConstraintViolation( )
    {
        Assertions.assertTrue( WorkflowService.isConstraintViolation( new AppException( "dup", new SQLException( "dup", "23505" ) ) ) );
        Assertions.assertTrue( WorkflowService.isConstraintViolation( new SQLException( "dup", "23000" ) ) );
        Assertions.assertFalse( WorkflowService.isConstraintViolation( new AppException( "lost", new SQLException( "lost", "08S01" ) ) ) );
        Assertions.assertFalse( WorkflowService.isConstraintViolation( new IllegalStateException( "boom" ) ) );
    }

    /**
     * Normal path: the initial state is created and every reflexive action runs and is committed.
     */
    @Test
    public void testReflexiveActionsCommitted( )
    {
        State state = WorkflowService.getStateInOwnTransactions( workflowService( Set.of( ) ), stateService( ), resourceWorkflowService( CreateMode.NORMAL ),
                actionService( 1, 2 ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, 1, Locale.FRENCH );

        Assertions.assertEquals( ID_INITIAL_STATE, state.getId( ) );
        Assertions.assertNotNull( readKey( KEY_STATE ) );
        Assertions.assertNotNull( readKey( KEY_ACTION + 1 ) );
        Assertions.assertNotNull( readKey( KEY_ACTION + 2 ) );
        Assertions.assertEquals( List.of( 1, 2 ), _listActionsRun );
    }

    /**
     * A resource that already has a state: nothing is created and no reflexive action runs.
     */
    @Test
    public void testExistingStateUnchanged( )
    {
        writeKey( KEY_STATE, String.valueOf( ID_INITIAL_STATE ) );

        State state = WorkflowService.getStateInOwnTransactions( workflowService( Set.of( ) ), stateService( ), resourceWorkflowService( CreateMode.NORMAL ),
                actionService( 1 ), ID_RESOURCE, RESOURCE_TYPE, ID_WORKFLOW, 1, Locale.FRENCH );

        Assertions.assertEquals( ID_INITIAL_STATE, state.getId( ) );
        Assertions.assertTrue( _listActionsRun.isEmpty( ), "No reflexive action must run on a resource that already has a state" );
        Assertions.assertNull( readKey( KEY_ACTION + 1 ) );
    }

    // Fakes

    private IWorkflowService workflowService( Set<Integer> setFailingActions )
    {
        return (IWorkflowService) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IWorkflowService.class
        }, ( proxy, method, args ) -> {
            switch( method.getName( ) )
            {
                case "findByPrimaryKey":
                    Workflow workflow = new Workflow( );
                    workflow.setId( ID_WORKFLOW );
                    return workflow;
                case "getInitialResourceWorkflow":
                    ResourceWorkflow resourceWorkflow = new ResourceWorkflow( );
                    resourceWorkflow.setIdResource( (Integer) args [0] );
                    resourceWorkflow.setResourceType( (String) args [1] );
                    resourceWorkflow.setWorkFlow( (Workflow) args [2] );
                    resourceWorkflow.setExternalParentId( (Integer) args [3] );
                    resourceWorkflow.setState( initialState( ) );
                    return resourceWorkflow;
                case "doProcessAction":
                    int nIdAction = (Integer) args [2];
                    _listActionsRun.add( nIdAction );
                    writeKey( KEY_ACTION + nIdAction, "done" );
                    if ( setFailingActions.contains( nIdAction ) )
                    {
                        throw new IllegalStateException( "Task of the action " + nIdAction + " failed" );
                    }
                    return null;
                default:
                    throw new UnsupportedOperationException( method.getName( ) );
            }
        } );
    }

    private IStateService stateService( )
    {
        return (IStateService) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IStateService.class
        }, ( proxy, method, args ) -> {
            if ( "findByResource".equals( method.getName( ) ) )
            {
                return ( readKey( KEY_STATE ) != null ) ? initialState( ) : null;
            }
            throw new UnsupportedOperationException( method.getName( ) );
        } );
    }

    private enum CreateMode
    {
        NORMAL, CONCURRENT, FAILING
    }

    private IResourceWorkflowService resourceWorkflowService( CreateMode mode )
    {
        return (IResourceWorkflowService) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IResourceWorkflowService.class
        }, ( proxy, method, args ) -> {
            if ( "create".equals( method.getName( ) ) )
            {
                String strIdState = String.valueOf( ( (ResourceWorkflow) args [0] ).getState( ).getId( ) );

                if ( mode == CreateMode.CONCURRENT )
                {
                    // Another thread creates and commits the state first: the insert below hits the primary key
                    Thread thread = new Thread( ( ) -> writeKey( KEY_STATE, strIdState ) );
                    thread.start( );
                    thread.join( );
                }

                writeKey( KEY_STATE, strIdState );

                if ( mode == CreateMode.FAILING )
                {
                    throw new IllegalStateException( "Creation of the state failed" );
                }
                return null;
            }
            throw new UnsupportedOperationException( method.getName( ) );
        } );
    }

    private IActionService actionService( Integer... actionIds )
    {
        return (IActionService) Proxy.newProxyInstance( getClass( ).getClassLoader( ), new Class<?> [ ] {
                IActionService.class
        }, ( proxy, method, args ) -> {
            if ( "getListActionByFilter".equals( method.getName( ) ) )
            {
                List<Action> listActions = new ArrayList<>( );
                for ( Integer nId : actionIds )
                {
                    Action action = new Action( );
                    action.setId( nId );
                    action.setName( "action " + nId );
                    action.setAutomaticReflexiveAction( true );
                    listActions.add( action );
                }
                return listActions;
            }
            throw new UnsupportedOperationException( method.getName( ) );
        } );
    }

    private static State initialState( )
    {
        State state = new State( );
        state.setId( ID_INITIAL_STATE );
        state.setName( "Initial" );
        state.setInitialState( true );
        return state;
    }

    // core_datastore helpers: DAOUtil uses the connection of the current Lutece transaction

    private static void writeKey( String strKey, String strValue )
    {
        try ( DAOUtil daoUtil = new DAOUtil( "INSERT INTO core_datastore ( entity_key, entity_value ) VALUES ( ?, ? )" ) )
        {
            daoUtil.setString( 1, strKey );
            daoUtil.setString( 2, strValue );
            daoUtil.executeUpdate( );
        }
    }

    private static String readKey( String strKey )
    {
        try ( DAOUtil daoUtil = new DAOUtil( "SELECT entity_value FROM core_datastore WHERE entity_key = ?" ) )
        {
            daoUtil.setString( 1, strKey );
            daoUtil.executeQuery( );
            return daoUtil.next( ) ? daoUtil.getString( 1 ) : null;
        }
    }

    private static void deleteKeys( )
    {
        try ( DAOUtil daoUtil = new DAOUtil( "DELETE FROM core_datastore WHERE entity_key LIKE ?" ) )
        {
            daoUtil.setString( 1, KEY_PREFIX + "%" );
            daoUtil.executeUpdate( );
        }
    }
}
