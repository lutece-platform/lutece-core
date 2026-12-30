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
package fr.paris.lutece.portal.service.admin;

import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import fr.paris.lutece.portal.service.init.StartupLog;
import fr.paris.lutece.portal.service.security.AccessLogService;
import java.util.Collection;
import java.util.Enumeration;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import javax.security.auth.login.LoginException;

import jakarta.enterprise.inject.spi.CDI;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserAccessCodeResolver;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.authentication.AdminAuthentication;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminAuthentication;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.http.SessionAttributeCache;
import fr.paris.lutece.util.http.SessionLock;
import fr.paris.lutece.util.url.UrlItem;

/**
 * This class provides a security service to register and check user authentication
 */
public final class AdminAuthenticationService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /**
     * Session attribute that stores the AdminUser object attached to the session
     */
    private static final String ATTRIBUTE_ADMIN_USER = "lutece_admin_user";
    private static final String ATTRIBUTE_ADMIN_CREDENTIALS = "lutece_admin_credentials";
    private static final String PROPERTY_LOGIN_NEXT_URL_MAX_LENGTH = "lutece.admin.loginNextUrl.maxLength";
    private static final int DEFAULT_LOGIN_NEXT_URL_MAX_LENGTH = 2048;
    private static final String ATTRIBUTE_ADMIN_LOGIN_NEXT_URL = "luteceAdminLoginNextUrl";
    private static final String HEADER_FETCH_DESTINATION = "Sec-Fetch-Dest";
    private static final String FETCH_DESTINATION_PAGE = "document";
    private static final String HEADER_REQUESTED_WITH = "X-Requested-With";
    private static final String HEADER_ACCEPT = "Accept";
    private static final String CONTENT_TYPE_PAGE = "text/html";

    private static final String CONSTANT_ACTION_LOGIN_ADMINUSER = "user.loginAdminUser";
    private static final String CONSTANT_ACTION_LOGOUT_ADMINUSER = "user.logoutAdminUser";
    private static final String CONSTANT_BO = "BO";

    private static AdminAuthenticationService _singleton = new AdminAuthenticationService( );
    private static AdminAuthentication _authentication;
    private static boolean _bUseDefaultModule;

    /**
     * Private constructor
     */
    private AdminAuthenticationService( )
    {
    }

    /**
     * Initialize service
     */
    public static synchronized void init( )
    {
        _authentication = CDI.current().select(AdminAuthentication.class ).get( );
        StartupLog.MILESTONES.info( "Authentication module loaded : {}", ( ) -> _authentication.getAuthServiceName( ) );

        if ( LuteceDefaultAdminAuthentication.class.isAssignableFrom( _authentication.getClass( ) ) )
        {
            _bUseDefaultModule = true;
            LOGGER.debug( "Default module is used for authentication" );
        }
        
    }

    /**
     * Get the unique instance of the Security Service
     * 
     * @return The instance
     */
    public static AdminAuthenticationService getInstance( )
    {
        return _singleton;
    }

    /**
     * Check whether the authentication service is configurer on the default module.
     * 
     * @return true if the default module is in use, false if another module is used
     */
    public boolean isDefaultModuleUsed( )
    {
        return _bUseDefaultModule;
    }

    /**
     * Writes in the access log the opening or the end of the session of a user who did not use the login form, as this form does
     *
     * @param strAction
     *            the action: login or logout
     * @param user
     *            the user
     */
    private static void logConnection( String strAction, AdminUser user )
    {
        CDI.current( ).select( AccessLogService.class ).get( ).info( AccessLoggerConstants.EVENT_TYPE_CONNECT, strAction, user, null, CONSTANT_BO );
    }

    /**
     * Gets the AdminUser attached to the current Http session
     *
     * @return A valid AdminUser object if found
     * @param request
     *            The Http request
     * @throws AccessDeniedException
     *             If the user cannot have access
     * @throws UserNotSignedException
     *             If the user is not signed
     */
    public AdminUser getRemoteUser( HttpServletRequest request ) throws UserNotSignedException, AccessDeniedException
    {
        AdminUser user = getRegisteredUser( request );

        if ( _authentication.isExternalAuthentication( ) )
        {
            // the user may not be registered by Lutece yet, or may have changed in the external module
            AdminUser externalUser = _authentication.getHttpAuthenticatedUser( request );

            if ( externalUser == null )
            {
                if ( user == null )
                {
                    throw new UserNotSignedException( );
                }
                throw new AccessDeniedException( "User not found while retrieving from external authentication" );
            }

            if ( user == null || !isSameUser( externalUser, user ) )
            {
                user = openExternalSession( request, externalUser );
            }
        }
        else
        // if not external authentication, just check if user is null or not
        {
            if ( user == null )
            {
                // user is not signed
                throw new UserNotSignedException( );
            }

            checkCredentials( request, user );
        }

        return user;
    }

    /**
     * Opens the session of a user known by the external authentication. The first of the simultaneous requests of a session does it, the others then find
     * the user in the session and go on.
     *
     * @param request
     *            The Http request
     * @param externalUser
     *            The user given by the external authentication
     * @return the user of the session, when another request opened it
     * @throws AccessDeniedException
     *             If the user cannot have access. The session then has no user any more
     * @throws UserNotSignedException
     *             Once the session is opened by this request
     */
    private AdminUser openExternalSession( HttpServletRequest request, AdminUser externalUser ) throws UserNotSignedException, AccessDeniedException
    {
        // The same steps as registerUser: read the other one before changing one of them
        SessionUser sessionUser;
        try
        {
            // read in the database before the lock
            sessionUser = loadSessionUser( externalUser );
        }
        catch( AccessDeniedException e )
        {
            // the user of the session is not the one who signs in
            unregisterUser( request );
            throw e;
        }

        AdminUser previous;
        ReentrantLock lock = SessionLock.of( request );
        lock.lock( );
        try
        {
            previous = (AdminUser) SessionAttributeCache.readAttributeAgain( request, ATTRIBUTE_ADMIN_USER );

            if ( previous != null )
            {
                if ( isSameUser( externalUser, previous ) )
                {
                    return previous;
                }
                unregisterUser( request );
            }

            SessionLock.renewSessionId( request );
            registerSessionUser( request, sessionUser );
        }
        finally
        {
            lock.unlock( );
        }

        AdminUserService.updateDateLastLogin( externalUser.getUserId( ) );
        if ( previous != null )
        {
            logConnection( CONSTANT_ACTION_LOGOUT_ADMINUSER, previous );
        }
        logConnection( CONSTANT_ACTION_LOGIN_ADMINUSER, externalUser );

        // Start a new session
        throw new UserNotSignedException( );
    }

    /**
     * Checks user's login with the Authentication service.
     * 
     * @param request
     *            The Http request
     * @param strAccessCode
     *            The user's login
     * @param strPassword
     *            The user's password
     * @throws LoginException
     *             The LoginException
     */
    public void loginUser( HttpServletRequest request, final String strAccessCode, final String strPassword ) throws LoginException
    {
        AdminUser user = _authentication.login( strAccessCode, strPassword, request );

        SessionUser sessionUser;
        try
        {
            // read in the database before the lock
            sessionUser = loadSessionUser( user );
        }
        catch( UserNotSignedException | AccessDeniedException e )
        {
            // the module accepted the password: the account is the one it gave, never what was typed
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LOGIN_FAILED, SecurityRefusalLog.REASON_ACCOUNT_NOT_ACTIVE, user.getAccessCode( ), request, "AdminLogin" );
            LoginException refusal = new LoginException( );
            refusal.initCause( e );
            throw refusal;
        }

        ReentrantLock lock = SessionLock.of( request );
        lock.lock( );
        try
        {
            SessionLock.renewSessionId( request );
            registerSessionUser( request, sessionUser );
        }
        finally
        {
            lock.unlock( );
        }

        // once the session is open
        AccessLogService accessLogService = CDI.current( ).select( AccessLogService.class ).get( );
        accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_LOGIN_ADMINUSER, user, null, CONSTANT_BO );

        AdminUserService.updateDateLastLogin( user.getUserId( ) );
    }

    /**
     * Logout the user
     * 
     * @param request
     *            The HTTP request
     */
    public void logoutUser( HttpServletRequest request )
    {
        AdminUser user;

        try
        {
            user = getRemoteUser( request );
        }
        catch( AccessDeniedException | UserNotSignedException e )
        {
            return;
        }

        _authentication.logout( user );
        unregisterUser( request );

        AccessLogService accessLogService = CDI.current( ).select( AccessLogService.class ).get( );
        accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_LOGOUT_ADMINUSER, user, null, CONSTANT_BO );

    }

    /**
     * Tells whether the user given by the external authentication is still the user of the session. The user of the session carries the stored access
     * code, the external authentication the one it knows, whose case may differ where the access codes are compared without case (MariaDB/MySQL,
     * PostgreSQL with the collation lutece_ci): the two then designate the same user if the access code of the external authentication resolves to
     * the user of the session.
     *
     * @param newUser
     *            the user given by the external authentication
     * @param user
     *            the user of the session
     * @return true if both designate the same user
     */
    static boolean isSameUser( AdminUser newUser, AdminUser user )
    {
        if ( newUser.getAccessCode( ).equals( user.getAccessCode( ) ) )
        {
            return true;
        }

        // only when the access codes differ: the user of the session is then looked up once
        return AdminUserAccessCodeResolver.findUserId( newUser.getAccessCode( ) ) == user.getUserId( );
    }

    /**
     * Bind user : complete module user with local settings (roles, etc)
     *
     * @param user
     *            The current user
     * @throws AccessDeniedException
     *             If the user cannot have access
     * @throws UserNotSignedException
     *             If the user is not signed
     * @return The AdminUser
     */
    private <T extends AdminUser> T bindUser(T user) throws AccessDeniedException, UserNotSignedException 
    {
        if ( user == null )
        {
            throw new UserNotSignedException( );
        }

        // retrieve the user in local system from the access code
        T bindUser = AdminUserHome.findUserByLogin( user.getAccessCode( ),user );

        // only allow a user that is marked active
        if ( ( bindUser == null ) || ( !bindUser.isStatusActive( ) ) )
        {
            throw new AccessDeniedException( "User " + bindUser + " is null or not active" );
        }

        // set the rights for this user
        bindUser.setRights( AdminUserHome.getRightsListForUser( bindUser.getUserId( ) ) );

        // set the rights for this user
        bindUser.setRoles( AdminUserHome.getRolesListForUser( bindUser.getUserId( ) ) );

        // set the workgroups for this user
        bindUser.setUserWorkgroups( AdminWorkgroupHome.getUserWorkgroups( bindUser ).stream( ).map( x -> x.getCode( ) ).collect( Collectors.toList( ) ) );

        return user;
    }

   
    
    
    /**
     * Gives to the session the credentials read just after its request changed the account of its own administrator (a workgroup created,
     * his password changed): the session goes on, and keeps only what the account still has. The other sessions of the account go on if
     * they hold nothing withdrawn and if the password, the status and the level did not change.
     *
     * @param request
     *            the request
     */
    public void refreshCredentials( HttpServletRequest request )
    {
        AdminUser user = getRegisteredUser( request );
        AdminUserCredentialsService.Credentials credentials = AdminUserCredentialsService.getOwnChange( );

        if ( ( user != null ) && ( credentials != null ) )
        {
            credentials.restrict( user );
            SessionAttributeCache.setAttribute( request, ATTRIBUTE_ADMIN_USER, user );
            SessionAttributeCache.setAttribute( request, ATTRIBUTE_ADMIN_CREDENTIALS, credentials.account( ) );
        }
    }

    /**
     * Ends the session of an administrator whose account was removed, whose password, status or level changed, or who lost a right, a role
     * or a workgroup the session holds, after the login of this session
     *
     * @param request
     *            The Http request
     * @param user
     *            The user of the session
     * @throws UserNotSignedException
     *             if the session is ended
     */
    private void checkCredentials( HttpServletRequest request, AdminUser user ) throws UserNotSignedException
    {
        AdminUserCredentialsService.Credentials current = AdminUserCredentialsService.instance( ).getCredentials( user.getUserId( ) );
        String strAtLogin = (String) SessionAttributeCache.getAttribute( request, ATTRIBUTE_ADMIN_CREDENTIALS );

        if ( ( current == null ) || ( ( strAtLogin != null ) && !strAtLogin.equals( current.account( ) ) ) || !current.covers( user ) )
        {
            // the account was removed, its password, status or level changed, or a right, a role or a workgroup of the session was withdrawn after the login
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_SESSION_ENDED, SecurityRefusalLog.REASON_ACCOUNT_CHANGED, user.getAccessCode( ), request,
                    "AdminSession" );
            unregisterUser( request );
            throw new UserNotSignedException( );
        }

        if ( strAtLogin == null )
        {
            // session opened before this check existed
            SessionAttributeCache.setAttribute( request, ATTRIBUTE_ADMIN_CREDENTIALS, current.account( ) );
        }
    }

    /**
     * Registers a user in the Http session, without any password: the caller must have authenticated the person itself.
     * <p>
     * When the user is already the one of the session, only its data are replaced (rights, roles, workgroups). Otherwise a session is opened as the
     * login form does: the session gets a new id, the access log gets one line for the login, and one for the logout of the previous user if there was
     * one, and the date of the last login is updated. A caller that registers a user for the time of one request does all this at each request.
     * </p>
     * <p>
     * Call it before the response is committed, so that the cookie of the new id is sent, and never inside a database transaction. The other attributes of
     * the session are kept when the user changes. With an external authentication, a user who is not the external one is replaced at the next request. To
     * update the user of the session after a change of its account, call {@link #updateRegisteredUser}.
     * </p>
     * <p>
     * When the user is refused, the session is left as it is, with its previous user if there is one.
     * </p>
     *
     * @param request
     *            The Http request
     * @param user
     *            The current user
     * @throws AccessDeniedException
     *             If the user cannot have access
     * @throws UserNotSignedException
     *             If the user is not signed
     */
    public <T extends AdminUser> void registerUser( HttpServletRequest request,  T user ) throws AccessDeniedException, UserNotSignedException
    {
        // The same steps as openExternalSession: read the other one before changing one of them
        SessionUser sessionUser = loadSessionUser( user );
        // the id read in the database: the caller may give an access code only
        AdminUser newUser = sessionUser.user( );

        AdminUser replaced = null;
        ReentrantLock lock = SessionLock.of( request );
        lock.lock( );
        try
        {
            if ( replaceSessionUser( request, sessionUser ) )
            {
                return;
            }

            replaced = (AdminUser) SessionAttributeCache.readAttributeAgain( request, ATTRIBUTE_ADMIN_USER );
            if ( replaced != null )
            {
                // removed first: the session never keeps the previous user if its id cannot be renewed
                unregisterUser( request );
            }

            SessionLock.renewSessionId( request );
            registerSessionUser( request, sessionUser );
        }
        finally
        {
            lock.unlock( );
            if ( replaced != null )
            {
                logConnection( CONSTANT_ACTION_LOGOUT_ADMINUSER, replaced );
            }
        }

        logConnection( CONSTANT_ACTION_LOGIN_ADMINUSER, newUser );
        AdminUserService.updateDateLastLogin( newUser.getUserId( ) );
    }

    /**
     * Updates the data (rights, roles, workgroups) of the user of the session, after a change of its account. Does nothing when this user is not the one
     * of the session any more, for example after a logout in another tab: this method never signs a user in.
     *
     * @param request
     *            The Http request
     * @param user
     *            The user whose account was changed
     * @throws AccessDeniedException
     *             If the user cannot have access
     * @throws UserNotSignedException
     *             If the user is not signed
     */
    public void updateRegisteredUser( HttpServletRequest request, AdminUser user ) throws AccessDeniedException, UserNotSignedException
    {
        SessionUser sessionUser = loadSessionUser( user );

        ReentrantLock lock = SessionLock.of( request );
        lock.lock( );
        try
        {
            replaceSessionUser( request, sessionUser );
        }
        finally
        {
            lock.unlock( );
        }
    }

    /**
     * Replaces the data of the user of the session, only if it is the same user. To be called under the lock of the session.
     *
     * @param request
     *            The Http request
     * @param sessionUser
     *            The user and its credentials
     * @return true if the user is the one of the session
     */
    private boolean replaceSessionUser( HttpServletRequest request, SessionUser sessionUser )
    {
        AdminUser current = (AdminUser) SessionAttributeCache.readAttributeAgain( request, ATTRIBUTE_ADMIN_USER );
        if ( current == null || current.getUserId( ) != sessionUser.user( ).getUserId( ) )
        {
            return false;
        }
        registerSessionUser( request, sessionUser );
        return true;
    }

    /**
     * Reads all that the session of a user keeps. Not to be called under the lock of the session ({@link SessionLock}): it reads the database.
     *
     * @param user
     *            The user
     * @return the user with its rights, roles and workgroups, and its credentials
     * @throws AccessDeniedException
     *             If the user cannot have access
     * @throws UserNotSignedException
     *             If the user is not signed
     */
    private SessionUser loadSessionUser( AdminUser user ) throws AccessDeniedException, UserNotSignedException
    {
        AdminUser bindUser = bindUser( user );
        // password, status and level at the login, compared on each request (getRemoteUser) with the rights, roles and workgroups loaded
        return new SessionUser( bindUser, AdminUserCredentialsService.instance( ).getCredentials( bindUser.getUserId( ) ) );
    }

    /**
     * Writes a user in the session, without any read in the database
     *
     * @param request
     *            The Http request
     * @param sessionUser
     *            The user and its credentials
     */
    private void registerSessionUser( HttpServletRequest request, SessionUser sessionUser )
    {
        SessionAttributeCache.setAttribute( request, ATTRIBUTE_ADMIN_USER, sessionUser.user( ) );
        if ( sessionUser.credentials( ) != null )
        {
            SessionAttributeCache.setAttribute( request, ATTRIBUTE_ADMIN_CREDENTIALS, sessionUser.credentials( ).account( ) );
        }
    }

    /**
     * What the session of a user keeps
     *
     * @param user
     *            The user, with its rights, roles and workgroups
     * @param credentials
     *            The credentials of the user, null if the account does not exist any more
     */
    private record SessionUser( AdminUser user, AdminUserCredentialsService.Credentials credentials )
    {
    }
    
    
    

    /**
     * Unregister the user in the Http session
     * 
     * @param request
     *            The Http request
     */
    public void unregisterUser( HttpServletRequest request )
    {
        SessionAttributeCache.removeAttribute( request, ATTRIBUTE_ADMIN_USER );
        SessionAttributeCache.removeAttribute( request, ATTRIBUTE_ADMIN_CREDENTIALS );
    }

    /**
     * Gets the Lutece user registered in the Http session
     * 
     * @param request
     *            The HTTP request
     * @return The User registered or null if the user has not been registered
     */
    public AdminUser getRegisteredUser( HttpServletRequest request )
    {
        // Called many times per back office request: read once per request (network call with a distributed session)
        return (AdminUser) SessionAttributeCache.getAttribute( request, ATTRIBUTE_ADMIN_USER );
    }

    /**
     * Returns the authentication type : External or Lutece portal based
     * 
     * @return true if the user is already authenticated or false if it needs to login.
     */
    public boolean isExternalAuthentication( )
    {
        return _authentication.isExternalAuthentication( );
    }

    /**
     * Indicates whether the user's identity can be modified.
     *
     * @return true when the user is editable.
     */
    public boolean isUserIdentityEditable( )
    {
        return _authentication.isUserIdentityEditable( );
    }

    /**
     * Returns the Login page URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getLoginPageUrl( )
    {
        return _authentication.getLoginPageUrl( );
    }

    /**
     * Returns the modification password page URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getChangePasswordPageUrl( )
    {
        return _authentication.getChangePasswordPageUrl( );
    }

    /**
     * Returns the DoLogin URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getDoLoginUrl( )
    {
        return _authentication.getDoLoginUrl( );
    }

    /**
     * Returns the DoLogout URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getDoLogoutUrl( )
    {
        return _authentication.getDoLogoutUrl( );
    }

    /**
     * Returns the new account page URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getNewAccountPageUrl( )
    {
        return _authentication.getNewAccountPageUrl( );
    }

    /**
     * Returns the view account page URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getViewAccountPageUrl( )
    {
        return _authentication.getViewAccountPageUrl( );
    }

    /**
     * Returns the lost password URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getLostPasswordPageUrl( )
    {
        return _authentication.getLostPasswordPageUrl( );
    }

    /**
     * Returns the lost login URL of the Authentication Service
     * 
     * @return The URL
     */
    public String getLostLoginPageUrl( )
    {
        return _authentication.getLostLoginPageUrl( );
    }

    /**
     * Returns the user list
     *
     * @return the collection of all users from the module
     * @param strLastName
     *            The last name
     * @param strFirstName
     *            The first name
     * @param strEmail
     *            The email
     */
    public Collection<AdminUser> getUserListFromModule( String strLastName, String strFirstName, String strEmail )
    {
        return _authentication.getUserList( strLastName, strFirstName, strEmail );
    }

    /**
     *
     * @param strAccessCode
     *            The login
     * @return The AdminUser
     */
    public AdminUser getUserPublicDataFromModule( String strAccessCode )
    {
        return _authentication.getUserPublicData( strAccessCode );
    }

    /**
     * Set the admin login next url: the page asked before the login, opened again after it. Only a page read by GET is kept, with its
     * parameters encoded and within a maximum length: the fields of a form posted (POST) are never copied in an URL. Nothing is kept for a request
     * that carries a security token, no longer valid after the login, nor for a request a page sends in the background. The address already kept then
     * stays as it is.
     * 
     * @param request
     *            the HTTP request
     */
    public void setLoginNextUrl( HttpServletRequest request )
    {
        if ( !"GET".equalsIgnoreCase( request.getMethod( ) ) || hasSecurityToken( request ) || !isPageNavigation( request )
                || StringUtils.startsWithAny( request.getRequestURI( ), "//", "/\\" ) )
        {
            return;
        }

        UrlItem url = new UrlItem( request.getRequestURI( ) );
        Enumeration<String> enumParams = request.getParameterNames( );

        while ( enumParams.hasMoreElements( ) )
        {
            String strParamName = enumParams.nextElement( );

            url.addParameter( java.net.URLEncoder.encode( strParamName, java.nio.charset.StandardCharsets.UTF_8 ),
                    java.net.URLEncoder.encode( request.getParameter( strParamName ), java.nio.charset.StandardCharsets.UTF_8 ) );
        }

        String strNextUrl = url.getUrl( );

        if ( strNextUrl.length( ) > AppPropertiesService.getPropertyInt( PROPERTY_LOGIN_NEXT_URL_MAX_LENGTH, DEFAULT_LOGIN_NEXT_URL_MAX_LENGTH ) )
        {
            strNextUrl = request.getRequestURI( );
        }

        HttpSession session = request.getSession( true );
        session.setAttribute( ATTRIBUTE_ADMIN_LOGIN_NEXT_URL, strNextUrl );
    }

    /**
     * Tells whether the request carries a security token. The token is no longer valid once the user has signed in: the action it protects would be refused.
     *
     * @param request
     *            the request
     * @return true if the request has a security token
     */
    private static boolean hasSecurityToken( HttpServletRequest request )
    {
        return request.getParameter( SecurityTokenService.PARAMETER_TOKEN ) != null || request.getParameter( SecurityTokenHandler.MARK_CSRF_TOKEN ) != null;
    }

    /**
     * Tells whether the request opens a page in the browser, as opposed to the requests a page left open sends in the background (AJAX, frame).
     *
     * @param request
     *            the request
     * @return true if the request opens a page, or if nothing tells otherwise
     */
    private static boolean isPageNavigation( HttpServletRequest request )
    {
        String strDestination = request.getHeader( HEADER_FETCH_DESTINATION );
        if ( strDestination != null )
        {
            return FETCH_DESTINATION_PAGE.equals( strDestination );
        }

        // Header not sent: old browser, or plain http
        String strAccept = request.getHeader( HEADER_ACCEPT );
        return request.getHeader( HEADER_REQUESTED_WITH ) == null && ( strAccept == null || strAccept.contains( CONTENT_TYPE_PAGE ) );
    }

    /**
     * Returns the url (asked before login) to redirect after login
     * 
     * @param request
     *            The Http request
     * @return The url asked before login
     */
    public String getLoginNextUrl( HttpServletRequest request )
    {
        String strNextUrl = StringUtils.EMPTY;
        HttpSession session = request.getSession( false );

        if ( session != null )
        {
            strNextUrl = (String) session.getAttribute( ATTRIBUTE_ADMIN_LOGIN_NEXT_URL );
            session.removeAttribute( ATTRIBUTE_ADMIN_LOGIN_NEXT_URL );
        }

        return strNextUrl;
    }
    
    /**
     * 
     * @return the name of the authentication module load
     */
	public String getAuthServiceName() 
	{
		return _authentication.getAuthServiceName();
	}
    
}
