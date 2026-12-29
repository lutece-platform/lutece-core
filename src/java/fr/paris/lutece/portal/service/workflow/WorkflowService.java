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
package fr.paris.lutece.portal.service.workflow;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.workflowcore.business.action.Action;
import fr.paris.lutece.plugins.workflowcore.business.action.ActionFilter;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceWorkflow;
import fr.paris.lutece.plugins.workflowcore.business.state.State;
import fr.paris.lutece.plugins.workflowcore.business.workflow.Workflow;
import fr.paris.lutece.plugins.workflowcore.exception.ResourceWorkflowLockedException;
import fr.paris.lutece.plugins.workflowcore.service.action.ActionService;
import fr.paris.lutece.plugins.workflowcore.service.action.IActionService;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceWorkflowService;
import fr.paris.lutece.plugins.workflowcore.service.resource.ResourceWorkflowService;
import fr.paris.lutece.plugins.workflowcore.service.state.IStateService;
import fr.paris.lutece.plugins.workflowcore.service.state.StateService;
import fr.paris.lutece.plugins.workflowcore.service.workflow.IWorkflowService;
import fr.paris.lutece.portal.business.event.ResourceEvent;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.event.EventAction;
import fr.paris.lutece.portal.service.event.Type.TypeQualifier;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.util.AppException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.sql.TransactionManager;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 *
 * WorkflowService
 *
 */
@ApplicationScoped
public class WorkflowService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog ACTION_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final String PLUGIN_WORKFLOW_NAME = "workflow";
    private static final String BEAN_WORKFLOW_PROVIDER = "workflow.workflowProvider";
    private boolean _bServiceAvailable = true;
    
    @Inject
    @Named(fr.paris.lutece.plugins.workflowcore.service.workflow.WorkflowService.BEAN_SERVICE)
    private Instance<IWorkflowService> _service;
    @Inject
    @Named(BEAN_WORKFLOW_PROVIDER )
    private Instance<IWorkflowProvider> _provider;
    @Inject
    private Event<ResourceEvent> _resourceEvent;
    @Inject
    @Named( StateService.BEAN_SERVICE )
    private Instance<IStateService> _stateService;
    @Inject
    @Named( ResourceWorkflowService.BEAN_SERVICE )
    private Instance<IResourceWorkflowService> _resourceWorkflowService;
    @Inject
    @Named( ActionService.BEAN_SERVICE )
    private Instance<IActionService> _actionService;

    /**
     * Private constructor
     */
    @PostConstruct
    void init( )
    {	
            _bServiceAvailable = ( _service != null && _service.isResolvable( ) ) && ( _provider != null && _provider.isResolvable( ) );
        
    }

    /**
     * Returns the unique instance of the service
     * 
     * @return The instance of the service
     * @deprecated Use {@code @Inject} to obtain the {@link WorkflowService}
     *             instance. This method will be removed in future versions.
     */
    @Deprecated( since = "8.0", forRemoval = true )
    public static WorkflowService getInstance( )
    {
        return CDI.current( ).select( WorkflowService.class ).get( );
    }

    /**
     * Check if the workflow service is available. To be available, the following conditions must be verified :
     * <ul>
     * <li>the Bean service is not null</li>
     * <li>the plugin-workflow must be enable</li>
     * </ul>
     * 
     * @return true if the workflow service is available
     */
    public boolean isAvailable( )
    {
        // LUTECE-1273 : Condition ( _service != null && _provider != null ) in case the
        // plugin-workflow is removed from a webapp
        return _bServiceAvailable && ( _service != null && _service.isResolvable( ) ) && ( _provider != null  && _provider.isResolvable( )) && PluginService.isPluginEnable( PLUGIN_WORKFLOW_NAME );
    }

    /**
     * returns a list of actions possible for a given document based on the status of the document in the workflow and the user role
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param user
     *            the adminUser
     * @param nIdWorkflow
     *            the workflow id
     * @return a list of Action
     */
    public Collection<Action> getActions( int nIdResource, String strResourceType, int nIdWorkflow, User user )
    {
        if ( isAvailable( ) )
        {
            Collection<Action> listActions = _service.get( ).getActions( nIdResource, strResourceType, nIdWorkflow );

            return _provider.get().getActions( nIdResource, strResourceType, listActions, user );
        }

        return null;
    }

    /**
     * returns a list of actions possible for a given document based on the status of the document in the workflow and the user role
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param user
     *            the adminUser
     * @param nIdWorkflow
     *            the workflow id
     * @return a list of Action
     * @deprecated use getActions( int, String, int, User )
     */
    @Deprecated
    public Collection<Action> getActions( int nIdResource, String strResourceType, int nIdWorkflow, AdminUser user )
    {
        return getActions( nIdResource, strResourceType, nIdWorkflow, (User) user );
    }

    /**
     * returns a list of actions possible for a given document based on the status of the document in the workflow and the user role
     * 
     * @param listIdResource
     *            the list of resource id
     * @param strResourceType
     *            the document type
     * @param nIdExternalParentId
     *            the external parent identifier
     * @param nIdWorkflow
     *            the workflow id
     * @param user
     *            the User
     * @return a list of Action
     */
    public Map<Integer, List<Action>> getActions( List<Integer> listIdResource, String strResourceType, Integer nIdExternalParentId, int nIdWorkflow,
            User user )
    {
        if ( isAvailable( ) )
        {
            Map<Integer, List<Action>> mapActions = _service.get( ).getActions( listIdResource, strResourceType, nIdExternalParentId, nIdWorkflow );

            return _provider.get( ).getActions( strResourceType, mapActions, user );
        }

        return null;
    }

    /**
     * returns a list of actions possible for a given document based on the status of the document in the workflow and the user role
     * 
     * @param listIdResource
     *            the list of resource id
     * @param strResourceType
     *            the document type
     * @param nIdExternalParentId
     *            the external parent identifier
     * @param nIdWorkflow
     *            the workflow id
     * @param user
     *            the User
     * @return a list of Action
     * @deprecated getActions( List, String, Integer, int, User )
     */
    @Deprecated
    public Map<Integer, List<Action>> getActions( List<Integer> listIdResource, String strResourceType, Integer nIdExternalParentId, int nIdWorkflow,
            AdminUser user )
    {
        return getActions( listIdResource, strResourceType, nIdExternalParentId, nIdWorkflow, (User) user );
    }

    /**
     * return true if a form is associate to the action
     *
     * @param nIdAction
     *            the action id
     * @param locale
     *            the loacle
     * @return true if a form is associate to the action
     */
    public boolean isDisplayTasksForm( int nIdAction, Locale locale )
    {
        return isAvailable( ) && _service.get( ).isDisplayTasksForm( nIdAction, locale );
    }

    /**
     * Proceed action given in parameter
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nIdAction
     *            the action id
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the request
     * @param locale
     *            locale
     * @param bIsAutomatic
     *            Is automatic
     * @deprecated use doProcessAction( int, String, int, Integer, HttpServletRequest, Locale, boolean, User )
     */
    @Deprecated
    public void doProcessAction( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request, Locale locale,
            boolean bIsAutomatic )
    {
        doProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId, request, locale, bIsAutomatic, null );
    }

    /**
     * Proceed action given in parameter
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nIdAction
     *            the action id
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the request
     * @param locale
     *            locale
     * @param bIsAutomatic
     *            Is automatic
     * @param user
     *            The User
     */
    public void doProcessAction( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request, Locale locale,
            boolean bIsAutomatic, User user )
    {
        if ( isAvailable( ) && canProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId, request, bIsAutomatic, user ) )
        {
            TransactionManager.beginTransaction( null );
            LOGGER.debug( "Transaction started for action with id = {}", nIdAction );                    
            
            try
            {
                String strUserAccessCode = bIsAutomatic ? null : _provider.get().getUserAccessCode( request, user );
                _service.get( ).doProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId, request, locale, bIsAutomatic, strUserAccessCode, user );
                TransactionManager.commitTransaction( null );
                LOGGER.debug( "Transaction committed for action with id = {}", nIdAction );
            }
            catch( ResourceWorkflowLockedException e )
            {
                // A concurrent action on the same resource: expected, the caller tells the user
                TransactionManager.rollBack( null );
                LOGGER.debug( "Transaction rollbacked for action with id = {} : {}", nIdAction, e.getMessage( ) );
                throw new AppException( e.getMessage( ), e, false );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                // counted by action: an automatic action that fails for each resource would fill the log. Nothing is to be repaired, all is rolled back
                ACTION_ERRORS.errorWithoutMessages( String.valueOf( nIdAction ), "The workflow action " + nIdAction + " failed on the resource " + nIdResource + " of type "
                        + strResourceType + " and is rolled back", e );
                throw new AppException( e.getMessage( ), e, false );
            }

            notifyResourceEvent( nIdResource, strResourceType );
        }
        else
        {
            LOGGER.debug( "The workflow action {} is not run on the resource {} of type {}: {}", nIdAction, nIdResource, strResourceType,
                    isAvailable( ) ? "refused by the workflow (state, right or prerequisite)" : "the workflow is not available" );
        }
    }

    /**
     * returns the actions history performed on a resource
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param request
     *            the request
     * @param nIdWorkflow
     *            the workflow id
     * @param locale
     *            the locale
     * @return the history of actions performed on a resource
     * @deprecated use getDisplayDocumentHistory( int, String, int, HttpServletRequest, Locale, User )
     */
    @Deprecated
    public String getDisplayDocumentHistory( int nIdResource, String strResourceType, int nIdWorkflow, HttpServletRequest request, Locale locale )
    {
        return getDisplayDocumentHistory( nIdResource, strResourceType, nIdWorkflow, request, locale, null );
    }

    /**
     * returns the actions history performed on a resource
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param request
     *            the request
     * @param nIdWorkflow
     *            the workflow id
     * @param locale
     *            the locale
     * @param user
     *            The User
     * @return the history of actions performed on a resource
     */
    public String getDisplayDocumentHistory( int nIdResource, String strResourceType, int nIdWorkflow, HttpServletRequest request, Locale locale, User user )
    {
        return isAvailable( ) ? _provider.get( ).getDisplayDocumentHistory( nIdResource, strResourceType, nIdWorkflow, request, locale, user ) : null;
    }

    /**
     * returns the actions history performed on a resource
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param request
     *            the request
     * @param nIdWorkflow
     *            the workflow id
     * @param locale
     *            the locale
     * @param model
     *            The model to add to the default model
     * @param strTemplate
     *            The template
     * @return the history of actions performed on a resource
     * @deprecated use getDisplayDocumentHistory( int, String, int, HttpServletRequest, Locale, Map, String, User )
     */
    @Deprecated
    public String getDisplayDocumentHistory( int nIdResource, String strResourceType, int nIdWorkflow, HttpServletRequest request, Locale locale,
            Map<String, Object> model, String strTemplate )
    {
        return getDisplayDocumentHistory( nIdResource, strResourceType, nIdWorkflow, request, locale, model, strTemplate, null );
    }

    /**
     * returns the actions history performed on a resource
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param request
     *            the request
     * @param nIdWorkflow
     *            the workflow id
     * @param locale
     *            the locale
     * @param model
     *            The model to add to the default model
     * @param strTemplate
     *            The template
     * @param user
     *            The User
     * @return the history of actions performed on a resource
     */
    public String getDisplayDocumentHistory( int nIdResource, String strResourceType, int nIdWorkflow, HttpServletRequest request, Locale locale,
            Map<String, Object> model, String strTemplate, User user )
    {
        if ( !isAvailable( ) )
        {
            return null;
        }
        try
        {
            return _provider.get().getDisplayDocumentHistory( nIdResource, strResourceType, nIdWorkflow, request, locale, model, strTemplate, user );
        }
        catch( NoSuchMethodError ex )
        {
            LOGGER.error( "You are using a too old Workflow provider version. Please upgrade." );
            return _provider.get( ).getDisplayDocumentHistory( nIdResource, strResourceType, nIdWorkflow, request, locale, user );
        }
    }

    /**
     * Perform the information on the various tasks associated with the given action specified in parameter
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the request
     * @param nIdAction
     *            the action id
     * @param locale
     *            the locale
     * @return null if there is no error in the task form else return the error message url
     * @deprecated use doSaveTasksForm( int, String, int, Integer, HttpServletRequest, Locale, User )
     */
    @Deprecated
    public String doSaveTasksForm( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request,
            Locale locale )
    {
        return doSaveTasksForm( nIdResource, strResourceType, nIdAction, nExternalParentId, request, locale, null );
    }

    /**
     * Perform the information on the various tasks associated with the given action specified in parameter
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the request
     * @param nIdAction
     *            the action id
     * @param locale
     *            the locale
     * @param user
     *            the user
     * @return null if there is no error in the task form else return the error message url
     */
    public String doSaveTasksForm( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request, Locale locale,
            User user )
    {
        if ( isAvailable( ) )
        {
            String strError = _provider.get( ).doValidateTasksForm( nIdResource, strResourceType, nIdAction, request, locale, user );

            if ( StringUtils.isNotBlank( strError ) )
            {
                return strError;
            }

            doProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId, request, locale, false, user );
        }

        return null;
    }

    /**
     * Get the list of ids of resources of a given type that are in a given state
     * 
     * @param nIdState
     *            The id of the state of resources to get
     * @param strResourceType
     *            The type of resources to get
     * @return The list of resources matching both given state id and resource given. Return an empty list if no resource was found, or if the state does not
     *         exist.
     */
    public List<Integer> getResourceIdListByIdState( int nIdState, String strResourceType )
    {
        if ( isAvailable( ) )
        {
            return _service.get( ).getResourceIdListByIdState( nIdState, strResourceType );
        }

        return null;
    }

    /**
     * Get the list of ids of resources of a given type that are in a given state 
     * and have a specific external parent id
     * 
     * @param nIdState
     *            The id of the state of resources to get
     * @param strResourceType
     *            The type of resources to get
     * @return The list of resources matching both given state id and resource given. Return an empty list if no resource was found, or if the state does not
     *         exist.
     */
    public List<Integer> getResourceIdListByIdState( int nIdState, String strResourceType, int nExternalParentId )
    {
        if ( isAvailable( ) )
        {
            return _service.get( ).getResourceIdListByIdState( nIdState, strResourceType, nExternalParentId );
        }

        return null;
    }
    
    
    /**
     * Remove in every workflows the resource specified in parameter
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     */
    public void doRemoveWorkFlowResource( int nIdResource, String strResourceType )
    {
        if ( isAvailable( ) )
        {
            TransactionManager.beginTransaction( null );

            try
            {
                _service.get( ).doRemoveWorkFlowResource( nIdResource, strResourceType );
                TransactionManager.commitTransaction( null );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                throw new AppException( e.getMessage( ), e );
            }
        }
    }

    /**
     * Remove list of resource workflow by list id
     * 
     * @param lListIdResource
     *            list of id resource
     * @param strResourceType
     *            the ressource type
     * @param nIdWorflow
     *            the workflow id
     */
    public void doRemoveWorkFlowResourceByListId( List<Integer> lListIdResource, String strResourceType, Integer nIdWorflow )
    {
        if ( isAvailable( ) )
        {
            TransactionManager.beginTransaction( null );

            try
            {
                _service.get( ).doRemoveWorkFlowResourceByListId( lListIdResource, strResourceType, nIdWorflow );
                TransactionManager.commitTransaction( null );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                throw new AppException( e.getMessage( ), e );
            }
        }
    }

    /**
     * returns the tasks form
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param request
     *            the request
     * @param nIdAction
     *            the action id
     * @param locale
     *            the locale
     * @return the tasks form associated to the action
     *
     * @deprecated use getDisplayTasksForm( int, String, int, HttpServletRequest, Locale, User )
     */
    @Deprecated
    public String getDisplayTasksForm( int nIdResource, String strResourceType, int nIdAction, HttpServletRequest request, Locale locale )
    {
        return getDisplayTasksForm( nIdResource, strResourceType, nIdAction, request, locale, null );

    }

    /**
     * returns the tasks form
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param request
     *            the request
     * @param nIdAction
     *            the action id
     * @param locale
     *            the locale
     * @param user
     *            the user
     * @return the tasks form associated to the action
     *
     */
    public String getDisplayTasksForm( int nIdResource, String strResourceType, int nIdAction, HttpServletRequest request, Locale locale, User user )
    {
        return isAvailable( ) ? _provider.get( ).getDisplayTasksForm( nIdResource, strResourceType, nIdAction, request, locale, user ) : null;
    }

    /**
     * Check that a given user is allowed to view a resource depending the state of the resource
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param user
     *            the User
     * @param nIdWorkflow
     *            the workflow id
     * @return a list of Action
     */
    public boolean isAuthorized( int nIdResource, String strResourceType, int nIdWorkflow, User user )
    {
        return isAvailable( ) && _provider.get( ).isAuthorized( nIdResource, strResourceType, nIdWorkflow, user );
    }

    /**
     * Check that a given user is allowed to view a resource depending the state of the resource
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param user
     *            the User
     * @param nIdWorkflow
     *            the workflow id
     * @return a list of Action
     * @deprecated use isAuthorized( int, String, int, User )
     */
    @Deprecated
    public boolean isAuthorized( int nIdResource, String strResourceType, int nIdWorkflow, AdminUser user )
    {
        return isAuthorized( nIdResource, strResourceType, nIdWorkflow, (User) user );
    }

    /**
     * Get all authorized resource Id
     * 
     * @param strResourceType
     *            the resource type
     * @param nIdWorkflow
     *            the workflow id
     * @param nIdWorkflowState
     *            The workflow state id or -1 for all workflow states
     * @param nExternalParentId
     *            The external parent id
     * @param user
     *            the User
     * @return a list resource id
     */
    public List<Integer> getAuthorizedResourceList( String strResourceType, int nIdWorkflow, int nIdWorkflowState, Integer nExternalParentId, User user )
    {
        return isAvailable( ) ? _provider.get( ).getAuthorizedResourceList( strResourceType, nIdWorkflow, nIdWorkflowState, nExternalParentId, user ) : null;
    }

    /**
     * Get all authorized resource Id
     * 
     * @param strResourceType
     *            the resource type
     * @param nIdWorkflow
     *            the workflow id
     * @param nIdWorkflowState
     *            The workflow state id or -1 for all workflow states
     * @param nExternalParentId
     *            The external parent id
     * @param user
     *            the User
     * @return a list resource id
     * @deprecated use getAuthorizedResourceList( String, int, int, Integer, User )
     */
    @Deprecated
    public List<Integer> getAuthorizedResourceList( String strResourceType, int nIdWorkflow, int nIdWorkflowState, Integer nExternalParentId, AdminUser user )
    {
        return getAuthorizedResourceList( strResourceType, nIdWorkflow, nIdWorkflowState, nExternalParentId, (User) user );

    }

    /**
     * Get all authorized resource Id by list of state
     * 
     * @param strResourceType
     *            the resource type
     * @param nIdWorkflow
     *            the workflow id
     * @param lListIdWorkflowState
     *            The workflow state <b>id or null</b> for all workflow states
     * @param nExternalParentId
     *            the externbal parent identifier
     * @param user
     *            the User
     * @return a list resource id
     */
    public List<Integer> getAuthorizedResourceList( String strResourceType, int nIdWorkflow, List<Integer> lListIdWorkflowState, Integer nExternalParentId,
            User user )
    {
        return isAvailable( ) ? _provider.get( ).getAuthorizedResourceList( strResourceType, nIdWorkflow, lListIdWorkflowState, nExternalParentId, user ) : null;
    }

    /**
     * Get all authorized resource Id by list of state
     * 
     * @param strResourceType
     *            the resource type
     * @param nIdWorkflow
     *            the workflow id
     * @param lListIdWorkflowState
     *            The workflow state <b>id or null</b> for all workflow states
     * @param nExternalParentId
     *            the externbal parent identifier
     * @param user
     *            the User
     * @return a list resource id
     * @deprecated use getAuthorizedResourceList( String, int, List, Integer, User )
     */
    @Deprecated
    public List<Integer> getAuthorizedResourceList( String strResourceType, int nIdWorkflow, List<Integer> lListIdWorkflowState, Integer nExternalParentId,
            AdminUser user )
    {
        return getAuthorizedResourceList( strResourceType, nIdWorkflow, lListIdWorkflowState, nExternalParentId, (User) user );
    }

    /**
     * return a reference list which contains a list enabled workflow
     * 
     * @param user
     *            the User
     * @param locale
     *            the locale
     * @return a reference list which contains a list enabled workflow
     */
    public ReferenceList getWorkflowsEnabled( User user, Locale locale )
    {
        return isAvailable( ) ? _provider.get( ).getWorkflowsEnabled( user, locale ) : null;
    }

    /**
     * return a reference list which contains a list enabled workflow
     * 
     * @param user
     *            the User
     * @param locale
     *            the locale
     * @return a reference list which contains a list enabled workflow
     * @deprecated use getWorkflowsEnabled( User, Locale )
     */
    @Deprecated
    public ReferenceList getWorkflowsEnabled( AdminUser user, Locale locale )
    {
        return getWorkflowsEnabled( (User) user, locale );
    }

    /**
     * returns all state of a given workflow
     * 
     * @param user
     *            the user
     * @param nIdWorkflow
     *            the workflow id
     * @return the state of a given document
     */
    public Collection<State> getAllStateByWorkflow( int nIdWorkflow, User user )
    {
        if ( isAvailable( ) )
        {
            Collection<State> listStates = _service.get( ).getAllStateByWorkflow( nIdWorkflow );

            return _provider.get( ).getAllStateByWorkflow( listStates, user );
        }

        return null;
    }

    /**
     * returns all state of a given workflow
     * 
     * @param user
     *            the adminUser
     * @param nIdWorkflow
     *            the workflow id
     * @return the state of a given document
     * @deprecated use getAllStateByWorkflow( int, User )
     */
    @Deprecated
    public Collection<State> getAllStateByWorkflow( int nIdWorkflow, AdminUser user )
    {
        return getAllStateByWorkflow( nIdWorkflow, (User) user );
    }

    /**
     * returns the state of a given document of the document in the workflow and the user role
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param nIdWorkflow
     *            the workflow id
     * @param nIdExternalParentId
     *            the external parent id
     *
     * <p>
     * It is recommended to use {@link WorkflowService#getState(int, String, int, Integer, Locale)} instead,
     * which lets you provide the locale from your environment or the incoming http request.
     * The default locale is set through the <code>lutece.i18n.defaultLocale</code> property.
     * </p>
     * @see WorkflowService#getState(int, String, int, Integer, Locale)
     * @return the state of a given document
     */
    public State getState( int nIdResource, String strResourceType, int nIdWorkflow, Integer nIdExternalParentId )
    {
        return getState( nIdResource, strResourceType, nIdWorkflow, nIdExternalParentId, I18nService.getDefaultLocale( ) );
    }

    /**
     * returns the state of a given document of the document in the workflow and the user role. When the resource has no state yet, it is created in the
     * initial state of the workflow and the automatic reflexive actions of this state are run.
     * <p>
     * Outside of a transaction of the caller, the initial state is created and committed in a transaction of its own, then each automatic reflexive action
     * runs in a transaction of its own. When one of these actions fails, its transaction is rolled back, the actions after it are not run, the resource
     * keeps its state (the initial state, or the state reached by the actions committed before) and the failure is logged in ERROR with the resource, the
     * workflow, the state, the action, the actions not run and the cause: the state is returned, the failure is not thrown, and the failing action and the
     * actions after it are not replayed by the next calls, since the resource now has a state (since 8.1.0; before, the whole transaction was rolled back,
     * the resource was left without any workflow state, and each call replayed every reflexive action). An action holding the resource concurrently is not
     * processed again (INFO). When another thread creates the state of the resource at the same time (constraint violation), its state is returned.
     * </p>
     * <p>
     * Inside a transaction of the caller (a Lutece transaction on the default pool, or a transaction managed by the container: JTA, CDI
     * {@code @Transactional}, active or marked rollback only), the state cannot be committed on its own: the
     * creation of the state and the reflexive actions join this transaction, and a failure of an action is thrown as an {@link AppException} and rolls the
     * transaction back, as before; the caller decides.
     * </p>
     *
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param nIdWorkflow
     *            the workflow id
     * @param nIdExternalParentId
     *            the external parent id
     * @param locale
     *            the locale. If the provided locale is null, default locale is set through the <code>lutece.i18n.defaultLocale</code> property.
     * @return the state of a given document
     */
    public State getState( int nIdResource, String strResourceType, int nIdWorkflow, Integer nIdExternalParentId, Locale locale )
    {
        if ( isAvailable( ) )
        {
            Locale localeUsed = locale != null ? locale : I18nService.getDefaultLocale( );

            if ( !isJoiningExistingTransaction( ) && _stateService.isResolvable( ) && _resourceWorkflowService.isResolvable( )
                    && _actionService.isResolvable( ) )
            {
                return getStateInOwnTransactions( _service.get( ), _stateService.get( ), _resourceWorkflowService.get( ), _actionService.get( ), nIdResource,
                        strResourceType, nIdWorkflow, nIdExternalParentId, localeUsed );
            }

            State state = null;
            TransactionManager.beginTransaction( null );

            try
            {
                state = _service.get( ).getState( nIdResource, strResourceType, nIdWorkflow, nIdExternalParentId, localeUsed );
                TransactionManager.commitTransaction( null );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                throw new AppException( e.getMessage( ), e );
            }

            return state;
        }

        return null;
    }

    /**
     * Returns the state of a resource, outside of a transaction of the caller: a missing state is created in the initial state of the workflow and
     * committed, then the automatic reflexive actions of this state run, each one in a transaction of its own. A failure of an action is rolled back and
     * logged, the actions after it are not run and the state is returned (see {@link #getState(int, String, int, Integer, Locale)}).
     *
     * @param workflowService
     *            the workflow service of the library
     * @param stateService
     *            the state service
     * @param resourceWorkflowService
     *            the resource workflow service
     * @param actionService
     *            the action service
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nIdWorkflow
     *            the workflow id
     * @param nIdExternalParentId
     *            the external parent id
     * @param locale
     *            the locale
     * @return the state of the resource, null when the resource has no state and the workflow has no initial state
     */
    static State getStateInOwnTransactions( IWorkflowService workflowService, IStateService stateService, IResourceWorkflowService resourceWorkflowService,
            IActionService actionService, int nIdResource, String strResourceType, int nIdWorkflow, Integer nIdExternalParentId, Locale locale )
    {
        State state;
        ResourceWorkflow resourceWorkflowCreated = null;

        // 1. The state, or the initial state, committed before any action runs
        TransactionManager.beginTransaction( null );

        try
        {
            state = stateService.findByResource( nIdResource, strResourceType, nIdWorkflow );

            if ( state == null )
            {
                Workflow workflow = workflowService.findByPrimaryKey( nIdWorkflow );

                if ( workflow != null )
                {
                    resourceWorkflowCreated = workflowService.getInitialResourceWorkflow( nIdResource, strResourceType, workflow, nIdExternalParentId );
                }

                if ( resourceWorkflowCreated != null )
                {
                    resourceWorkflowService.create( resourceWorkflowCreated );
                    state = resourceWorkflowCreated.getState( );
                }
            }

            TransactionManager.commitTransaction( null );
        }
        catch( Exception e )
        {
            if ( !isConstraintViolation( e ) )
            {
                TransactionManager.rollBack( null, e );
                throw new AppException( e.getMessage( ), e );
            }

            // Another thread may have just created the state of the resource (primary key of workflow_resource_workflow): its state is returned and its
            // reflexive actions are run by that thread
            TransactionManager.rollBack( null );
            State stateCreatedConcurrently = stateService.findByResource( nIdResource, strResourceType, nIdWorkflow );

            if ( stateCreatedConcurrently == null )
            {
                throw new AppException( e.getMessage( ), e );
            }

            LOGGER.debug( "Initial workflow state of the resource {} {} (workflow {}) created concurrently by another thread: state {} returned",
                    strResourceType, nIdResource, nIdWorkflow, stateCreatedConcurrently.getId( ) );

            return stateCreatedConcurrently;
        }

        if ( resourceWorkflowCreated == null )
        {
            return state;
        }

        // 2. The automatic reflexive actions of the initial state, each one in a transaction of its own
        ActionFilter actionFilter = new ActionFilter( );
        actionFilter.setIdWorkflow( nIdWorkflow );
        actionFilter.setIdStateBefore( state.getId( ) );
        actionFilter.setAutomaticReflexiveAction( true );

        List<Action> listReflexiveActions = actionService.getListActionByFilter( actionFilter );

        if ( listReflexiveActions != null )
        {
            for ( int i = 0; i < listReflexiveActions.size( ); i++ )
            {
                Action action = listReflexiveActions.get( i );

                if ( !processReflexiveAction( workflowService, action, nIdResource, strResourceType, nIdWorkflow, nIdExternalParentId, state, locale,
                        listReflexiveActions.subList( i + 1, listReflexiveActions.size( ) ) ) )
                {
                    break;
                }
            }
        }

        // An action may have moved the resource: return the state reached
        State stateReached = stateService.findByResource( nIdResource, strResourceType, nIdWorkflow );

        return ( stateReached != null ) ? stateReached : state;
    }

    /**
     * Processes an automatic reflexive action of the initial state in a transaction of its own. A failure is rolled back and logged, never thrown: the
     * state of the resource is already committed.
     *
     * @return true if the action is committed (or not processed because a concurrent action holds the resource), false if it failed
     */
    private static boolean processReflexiveAction( IWorkflowService workflowService, Action action, int nIdResource, String strResourceType, int nIdWorkflow,
            Integer nIdExternalParentId, State state, Locale locale, List<Action> listActionsNotRun )
    {
        TransactionManager.beginTransaction( null );

        try
        {
            workflowService.doProcessAction( nIdResource, strResourceType, action.getId( ), nIdExternalParentId, null, locale, true, null, null );
            TransactionManager.commitTransaction( null );

            return true;
        }
        catch( ResourceWorkflowLockedException e )
        {
            // A concurrent action holds the resource: it is processed by this action
            TransactionManager.rollBack( null );
            LOGGER.debug( "Automatic reflexive action {} not processed on the resource {} {}: {}", action.getId( ), strResourceType, nIdResource,
                    e.getMessage( ) );

            return true;
        }
        catch( Exception e )
        {
            // Rolled back without the exception: the ERROR below is the only one, and it is complete
            TransactionManager.rollBack( null );
            LOGGER.error( getReflexiveActionFailureMessage( action, state, nIdResource, strResourceType, nIdWorkflow, nIdExternalParentId,
                    listActionsNotRun, e ), e );

            return false;
        }
    }

    /**
     * Builds the message logged when an automatic reflexive action of the initial state fails: it is enough on its own to find the resource and to do by hand
     * what was not done.
     *
     * @return the message
     */
    static String getReflexiveActionFailureMessage( Action action, State state, int nIdResource, String strResourceType, int nIdWorkflow,
            Integer nIdExternalParentId, List<Action> listActionsNotRun, Exception cause )
    {
        String strActionsNotRun = listActionsNotRun.isEmpty( ) ? "none"
                : listActionsNotRun.stream( ).map( a -> a.getId( ) + " (" + a.getName( ) + ")" ).collect( Collectors.joining( ", " ) );

        return "Automatic reflexive action " + action.getId( ) + " (" + action.getName( ) + ") of the initial state " + state.getId( ) + " (" + state.getName( )
                + ") failed on the resource " + strResourceType + " " + nIdResource + " (workflow " + nIdWorkflow + ", external parent " + nIdExternalParentId
                + ") and was rolled back. The resource keeps its workflow state; this action and the reflexive actions not run after it are not replayed "
                + "and are to be done by hand. Reflexive actions not run: " + strActionsNotRun + ". Cause: " + cause.getClass( ).getName( ) + ": "
                + cause.getMessage( );
    }

    /**
     * Whether a failure, or one of its causes, is an integrity constraint violation (SQLSTATE class 23: duplicate key on MariaDB, MySQL, PostgreSQL, HSQLDB)
     *
     * @param e
     *            the failure
     * @return true for a constraint violation
     */
    static boolean isConstraintViolation( Throwable e )
    {
        for ( Throwable t = e; t != null; t = ( t.getCause( ) != t ) ? t.getCause( ) : null )
        {
            if ( ( t instanceof SQLException sqlException ) && ( sqlException.getSQLState( ) != null ) && sqlException.getSQLState( ).startsWith( "23" ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Whether the current thread already runs inside a transaction of a caller on the default pool: a Lutece transaction, or a transaction managed by the
     * container (JTA, CDI {@code @Transactional}), active or marked rollback only. See {@link TransactionManager#isTransactionInProgress}.
     *
     * @return true if a transaction of a caller is in progress
     */
    private static boolean isJoiningExistingTransaction( )
    {
        return TransactionManager.isTransactionInProgress( null );
    }

    /**
     * Execute action automatic
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param nIdWorkflow
     *            the workflow id
     * @param nExternalParentId
     *            the external parent id
     * @deprecated use executeActionAutomatic( int, String, int, Integer, User )
     */
    @Deprecated
    public void executeActionAutomatic( int nIdResource, String strResourceType, int nIdWorkflow, Integer nExternalParentId )
    {
        executeActionAutomatic( nIdResource, strResourceType, nIdWorkflow, nExternalParentId, null );
    }

    /**
     * Execute action automatic
     * 
     * @param nIdResource
     *            the document id
     * @param strResourceType
     *            the document type
     * @param nIdWorkflow
     *            the workflow id
     * @param nExternalParentId
     *            the external parent id
     * @param user
     *            the user
     */
    public void executeActionAutomatic( int nIdResource, String strResourceType, int nIdWorkflow, Integer nExternalParentId, User user )
    {
        if ( isAvailable( ) )
        {
            TransactionManager.beginTransaction( null );

            try
            {
                _service.get( ).executeActionAutomatic( nIdResource, strResourceType, nIdWorkflow, nExternalParentId, user );
                TransactionManager.commitTransaction( null );
            }
            catch( ResourceWorkflowLockedException e )
            {
                // A concurrent action on the same resource: expected
                TransactionManager.rollBack( null );
                LOGGER.debug( "Transaction rollbacked for resource {} {} : {}", strResourceType, nIdResource, e.getMessage( ) );
                throw new AppException( e.getMessage( ), e, false );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                ACTION_ERRORS.errorWithoutMessages( "automatic " + nIdWorkflow, "The automatic actions of the workflow " + nIdWorkflow + " failed on the resource " + nIdResource + " of type "
                        + strResourceType + " and are rolled back", e );
                throw new AppException( e.getMessage( ), e, false );
            }

            notifyResourceEvent( nIdResource, strResourceType );
        }
    }

    /**
     * Get the list of mass actions from a given id workflow
     * 
     * @param nIdWorkflow
     *            the id workflow
     * @return the list of mass actions
     */
    public List<Action> getMassActions( int nIdWorkflow )
    {
        return isAvailable( ) ? _service.get( ).getMassActions( nIdWorkflow ) : null;
    }

    /**
     * Get the list of mass actions from a given id workflow
     * 
     * @param nIdWorkflow
     *            the id workflow
     * @param nIdState
     * @param user
     * @return the list of mass actions
     */
    public Collection<Action> getMassActions( int nIdWorkflow, int nIdState, User user )
    {
        if ( !isAvailable( ) )
        {
            return null;
        }

        Collection<Action> listActions = _service.get( ).getMassActions( nIdWorkflow, nIdState );

        return _provider.get( ).getAuthorizedActions( listActions, user );
    }

    /**
     * Check if the action can be proceed for the given resource
     * 
     * @param nIdResource
     *            the id resource
     * @param strResourceType
     *            the resource type
     * @param nIdAction
     *            the id action
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the HTTP request
     * @param bIsAutomatic
     *            is automatic action
     * @return true if the action can proceed, false otherwise
     * @deprecated use canProcessAction( int, String, int, Integer, HttpServletRequest, User )
     */
    @Deprecated
    public boolean canProcessAction( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request,
            boolean bIsAutomatic )
    {
        return canProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId, request, bIsAutomatic, null );
    }

    /**
     * Check if the action can be proceed for the given resource
     * 
     * @param nIdResource
     *            the id resource
     * @param strResourceType
     *            the resource type
     * @param nIdAction
     *            the id action
     * @param nExternalParentId
     *            the external parent id
     * @param request
     *            the HTTP request
     * @param bIsAutomatic
     *            is automatic action
     * @param user
     *            the RBACUser
     * @return true if the action can proceed, false otherwise
     */
    public boolean canProcessAction( int nIdResource, String strResourceType, int nIdAction, Integer nExternalParentId, HttpServletRequest request,
            boolean bIsAutomatic, User user )
    {
        if ( isAvailable( ) && _service.get( ).canProcessAction( nIdResource, strResourceType, nIdAction, nExternalParentId ) )
        {
            if ( bIsAutomatic )
            {
                return true;
            }

            return _provider.get( ).canProcessAction( nIdResource, strResourceType, nIdAction, request, user );
        }

        return false;
    }

    /**
     * Proceed automatic reflexive actions of state given in parameter. This method should be called anytime a service changed the state of a resource without
     * proceeding a workflow action
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nIdState
     *            the state of the resource id
     * @param nIdExternalParent
     *            the external parent id*
     * @param locale
     *            locale
     * @deprecated use doProcessAutomaticReflexiveActions( int, String, int, Integer, Locale, User )
     */
    @Deprecated
    public void doProcessAutomaticReflexiveActions( int nIdResource, String strResourceType, int nIdState, Integer nIdExternalParent, Locale locale )
    {
        doProcessAutomaticReflexiveActions( nIdResource, strResourceType, nIdState, nIdExternalParent, locale, null );
    }

    /**
     * Proceed automatic reflexive actions of state given in parameter. This method should be called anytime a service changed the state of a resource without
     * proceeding a workflow action
     * 
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     * @param nIdState
     *            the state of the resource id
     * @param nIdExternalParent
     *            the external parent id*
     * @param locale
     *            locale
     * @param user
     *            the user
     */
    public void doProcessAutomaticReflexiveActions( int nIdResource, String strResourceType, int nIdState, Integer nIdExternalParent, Locale locale, User user )
    {
        if ( isAvailable( ) )
        {
            TransactionManager.beginTransaction( null );

            try
            {
                _service.get( ).doProcessAutomaticReflexiveActions( nIdResource, strResourceType, nIdState, nIdExternalParent, locale, user );
                TransactionManager.commitTransaction( null );
            }
            catch( ResourceWorkflowLockedException e )
            {
                // A concurrent action on the same resource: expected
                TransactionManager.rollBack( null );
                LOGGER.debug( "Transaction rollbacked for resource {} {} : {}", strResourceType, nIdResource, e.getMessage( ) );
                throw new AppException( e.getMessage( ), e, false );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( null );
                ACTION_ERRORS.errorWithoutMessages( "reflexive " + nIdState, "The automatic reflexive actions of the state " + nIdState + " failed on the resource " + nIdResource + " of type "
                        + strResourceType + " and are rolled back", e );
                throw new AppException( e.getMessage( ), e, false );
            }

            notifyResourceEvent( nIdResource, strResourceType );
        }
    }

    /**
     * Tells the change of a resource once its action is saved. A failure of an observer is written and not given to the caller, which would take the
     * action for a failed one and could run it again.
     *
     * @param nIdResource
     *            the resource id
     * @param strResourceType
     *            the resource type
     */
    private void notifyResourceEvent( int nIdResource, String strResourceType )
    {
        try
        {
            registerResourceEvent( nIdResource, strResourceType );
        }
        catch( RuntimeException e )
        {
            LOGGER.error( "The workflow action on the resource {} of type {} is saved, but an observer of its change failed (index, extension...)", nIdResource, strResourceType, e );
        }
    }

    /**
     * Create and process a ResourceEvent.
     * 
     * @param nIdResource
     * @param strResourceType
     */
    private void registerResourceEvent( int nIdResource, String strResourceType )
    {        
        ResourceEvent formResponseEvent = new ResourceEvent();
        formResponseEvent.setIdResource(String.valueOf(nIdResource));
        formResponseEvent.setTypeResource(strResourceType);

        _resourceEvent.select(new TypeQualifier(EventAction.UPDATE)).fire(formResponseEvent);
    }
}
