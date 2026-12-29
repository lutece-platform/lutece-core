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
package fr.paris.lutece.portal.web.user;

import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import fr.paris.lutece.portal.service.util.LoggedName;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.user.authentication.LuteceDefaultAdminUser;
import fr.paris.lutece.portal.business.user.log.UserLog;
import fr.paris.lutece.portal.business.user.log.UserLogHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.init.AppInfo;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.security.AccessLogService;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.portal.service.util.AppHTTPSService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.http.SecurityUtil;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.util.string.StringUtil;
import fr.paris.lutece.util.url.UrlItem;
import fr.paris.lutece.util.http.SessionAttributeCache;
import java.io.IOException;

import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginException;

import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * This class provides the user interface to manage login features ( login, logout, ... )
 */
@RequestScoped
@Named
public class AdminLoginJspBean implements Serializable
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog LOGIN_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final String REFUSED_TARGET_LOGIN = "AdminLogin";
    private static final String REFUSED_TARGET_FORGOTTEN = "AdminForgotten";
    private static final String REFUSED_TARGET_FORGOTTEN_PASSWORD = "AdminForgotPassword";
    private static final String REFUSED_TARGET_FORGOTTEN_LOGIN = "AdminForgotLogin";
    private static final String REFUSED_TARGET_CONTACT = "AdminFormContact";
    private static final RepeatedErrorLog UNTRUSTED_HOSTS = new RepeatedErrorLog( LOGGER );

    /**
     * Serial version UID
     */
    private static final long serialVersionUID = 1437296329596757569L;

    // //////////////////////////////////////////////////////////////////////////
    // Constants
    private static final String ERROR_INVALID_TOKEN = "Invalid security token";
    private static final String CONSTANT_EMAIL_DELIMITER = ";";
    private static final String CONSTANT_EMPTY_STRING = "";
    private static final String CONSTANT_SLASH = "/";
    private static final String CONSTANT_HTTP = "http";
    private static final String REGEX_ID = "^[\\d]+$";

    private static final String CONSTANT_ACTION_DORESETPASSWORD = "doResetPwd";
    private static final String CONSTANT_ACTION_DOFORGOTPASSWORD = "doForgotPwd";
    private static final String CONSTANT_ACTION_DOFORGOTLOGIN = "doForgotLogin";
    private static final String CONSTANT_ACTION_DOLOGOUT = "doLogout";
    private static final String CONSTANT_BO = "BO";

    // Non-sensitive UI preferences carried through logout (the Clear-Site-Data header wipes localStorage)
    private static final String PARAMETER_TABLER_THEME = "lutece-tabler-theme";
    private static final String PARAMETER_BO_READMODE = "lutece-bo-readmode";
    private static final String THEME_DARK = "dark";
    private static final String THEME_LIGHT = "light";
    private static final String READMODE_RTL = "rtl";

    // Jsp
    private static final String JSP_URL_MODIFY_DEFAULT_USER_PASSOWRD = "jsp/admin/user/ModifyDefaultUserPassword.jsp";
    private static final String JSP_URL_FORM_CONTACT = "AdminFormContact.jsp";
    private static final String JSP_URL_DO_ADMIN_LOGIN = "jsp/admin/DoAdminLogin.jsp";
    private static final String JSP_URL_ADMIN_LOGIN = "jsp/admin/AdminLogin.jsp";
    private static final String JSP_PATH_ADMIN = "jsp/admin/";
    private static final String JSP_URL_ADMIN_FORGOT_PASSWORD = JSP_PATH_ADMIN + "AdminForgotPassword.jsp";
    private static final String JSP_URL_ADMIN_FORGOT_LOGIN = JSP_PATH_ADMIN + "AdminForgotLogin.jsp";

    // Templates
    private static final String TEMPLATE_ADMIN_LOGIN = "admin/admin_login.html";
    private static final String TEMPLATE_ADMIN_FORGOT_PASSWORD = "admin/admin_forgot_password.html";
    private static final String TEMPLATE_ADMIN_RESET_PASSWORD = "admin/admin_reset_password.html";
    private static final String TEMPLATE_ADMIN_FORGOT_LOGIN = "admin/admin_forgot_login.html";
    private static final String TEMPLATE_ADMIN_FORM_CONTACT = "admin/admin_form_contact.html";
    private static final String TEMPLATE_ADMIN_EMAIL_FORM_CONTACT = "admin/admin_email_form_contact.html";
    private static final String MARK_MESSAGE = "message";
    private static final String MESSAGE_FORM_CONTACT_TOO_MANY = "portal.admin.message.admin_form_contact.tooManyMessages";
    private static final String PROPERTY_FORM_CONTACT_MAX_MESSAGES = "lutece.admin.formContact.maxMessages";
    private static final String PROPERTY_FORGOTTEN_MAX_REQUESTS = "lutece.admin.forgotten.maxRequests";
    private static final String PROPERTY_FORGOTTEN_INTERVAL_MINUTES = "lutece.admin.forgotten.intervalMinutes";
    private static final String MESSAGE_FORGOTTEN_TOO_MANY = "portal.admin.message.admin_forgot_password.tooManyRequests";
    private static final String LIMIT_FORM_CONTACT = "formContact:";
    private static final String LIMIT_FORGOTTEN = "forgotten:";
    private static final String PROPERTY_FORM_CONTACT_INTERVAL_MINUTES = "lutece.admin.formContact.intervalMinutes";
    // dates of the requests limited per client address (contact form, forgotten password and access code), this instance only
    private static final Map<String, Deque<Long>> _mapLimitedRequests = new ConcurrentHashMap<>( );
    private static final String TEMPLATE_ADMIN_EMAIL_FORGOT_PASSWORD = "admin/admin_email_forgot_password.html";
    private static final String TEMPLATE_ADMIN_EMAIL_FORGOT_LOGIN = "admin/admin_email_forgot_login.html";

    // Markers
    private static final String MARK_PARAMS_LIST = "params_list";
    private static final String MARK_FORGOT_PASSWORD_URL = "forgot_password_url";
    private static final String MARK_FORGOT_LOGIN_URL = "forgot_login_url";
    private static final String MARK_PARAM_VERSION = "version";
    private static final String MARK_SITE_NAME = "site_name";
    private static final String MARK_LOGIN_URL = "login_url";
    private static final String MARK_DO_ADMIN_LOGIN_URL = "do_admin_login_url";
    private static final String MARK_SITE_URL = "site_url";
    private static final String MARK_LOGIN = "login";
    private static final String MARK_USER_ID = "user_id";
    private static final String MARK_TOKEN = "token";
    private static final String MARK_TIMESTAMP = "timestamp";
    private static final String MARK_RESET_TOKEN_VALIDITY = "reset_password_validity";
    private static final String MARK_LOCK_RESET_TOKEN_TO_SESSION = "lock_reset_token_to_session";
    private static final String SESSION_ATTRIBUTE_USER = "lutece_admin_user"; // Used by all JSP

    // parameters
    private static final String PARAMETER_MESSAGE = "message_contact";
    private static final String PARAMETER_TOKEN = "token";
    private static final String PARAMETER_TIMESTAMP = "ts";

    // I18n message keys
    private static final String MESSAGE_ADMIN_SENDING_SUCCESS = "portal.admin.message.admin_form_contact.sendingSuccess";
    private static final String MESSAGE_EMAIL_SUBJECT = "portal.admin.admin_forgot_password.email.subject";
    private static final String MESSAGE_FORGOT_LOGIN_EMAIL_SUBJECT = "portal.admin.admin_forgot_login.email.subject";
    private static final String MESSAGE_FORGOT_LOGIN_SENDING_SUCCESS = "portal.admin.message.admin_forgot_login.sendingSuccess";
    private static final String MESSAGE_EMAIL_ADMIN_SUBJECT = "portal.admin.admin_form_contact.email.subject";
    private static final String MESSAGE_WRONG_EMAIL_FORMAT = "portal.admin.message.admin_forgot_login.wrongEmailFormat";
    private static final String MESSAGE_CONTROL_PASSWORD_NO_CORRESPONDING = "portal.users.message.password.confirm.error";
    private static final String MESSAGE_INVALID_RESET_TOKEN = "portal.admin.message.invalid.reset.token";
    private static final String MESSAGE_EXPIRED_RESET_TOKEN = "portal.admin.message.expired.reset.token";
    private static final String MESSAGE_RESET_PASSORWD_SUCCESS = "portal.admin.message.reset.password.success";
    private static final String MESSAGE_FORGOT_PASSWORD_NOT_FOUND = "portal.admin.message.admin_forgot_password.notFound";
    private static final String MESSAGE_FORGOT_PASSWORD_UNAVAILABLE = "portal.admin.message.admin_forgot_password.unavailable";
    private static final String MESSAGE_FORGOT_LOGIN_UNAVAILABLE = "portal.admin.message.admin_forgot_login.unavailable";

    // Properties
    private static final String PROPERTY_LEVEL = "askPasswordReinitialization.admin.level";

    @Inject
    private AccessLogService _accessLogService;
    
    @Inject
    private ISecurityTokenService _securityTokenService;
    
    /**
     * Returns the view of login form
     *
     * @param request
     *            The request
     * @param response
     *            The response
     * @return The HTML form
     * @throws IOException
     *             when redirection doesn't work
     */
    public String getLogin( HttpServletRequest request, HttpServletResponse response ) throws IOException
    {
        HashMap<String, Object> model = new HashMap<>( );

        HttpSession session = request.getSession( );

        if ( session != null )
        {
            // Invalidate a previous session
            SessionAttributeCache.removeAttribute( request, SESSION_ATTRIBUTE_USER );

            // Put real base url in session
            SessionAttributeCache.setAttribute( request, AppPathService.SESSION_BASE_URL, AppPathService.getBaseUrl( request ) );

            if ( !JSP_URL_ADMIN_LOGIN.equals( AdminAuthenticationService.getInstance( ).getLoginPageUrl( ) ) )
            {
                String strRedirectUrl = AdminAuthenticationService.getInstance( ).getLoginPageUrl( );
                if ( strRedirectUrl == null )
                {
                    strRedirectUrl = AppPathService.getAdminMenuUrl( );
                }
                response.sendRedirect( AppPathService.resolveRedirectUrl( request, strRedirectUrl ).getUrl( ) );
                return null;
            }

        }

        Locale locale = AdminUserService.getLocale( request );

        StringBuilder sbUrl = new StringBuilder( );

        if ( AppHTTPSService.isHTTPSSupportEnabled( ) )
        {
            sbUrl.append( AppHTTPSService.getHTTPSUrl( request ) );
        }
        else
        {
            sbUrl.append( AppPathService.getBaseUrl( request ) );
        }

        if ( !sbUrl.toString( ).endsWith( CONSTANT_SLASH ) )
        {
            sbUrl.append( CONSTANT_SLASH );
        }

        sbUrl.append( JSP_URL_DO_ADMIN_LOGIN );

        model.put( MARK_PARAM_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );
        model.put( MARK_FORGOT_PASSWORD_URL, AdminAuthenticationService.getInstance( ).getLostPasswordPageUrl( ) );
        model.put( MARK_FORGOT_LOGIN_URL, AdminAuthenticationService.getInstance( ).getLostLoginPageUrl( ) );
        model.put( MARK_DO_ADMIN_LOGIN_URL, sbUrl.toString( ) );
        model.put( MARK_TOKEN, _securityTokenService.getToken( request, TEMPLATE_ADMIN_LOGIN ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_LOGIN, locale, model );

        return template.getHtml( );
    }

    /**
     * Returns the view of forgot password form
     *
     * @param request
     *            The request
     * @return The HTML form
     */
    public String getForgotPassword( HttpServletRequest request )
    {
        Map<String, Object> model = new HashMap<>( );

        // Invalidate a previous session
        HttpSession session = request.getSession( );

        if ( session != null )
        {
            SessionAttributeCache.removeAttribute( request, SESSION_ATTRIBUTE_USER );
        }

        Locale locale = AdminUserService.getLocale( request );

        Enumeration<String> enumParams = request.getParameterNames( );
        ReferenceList listParams = new ReferenceList( );
        String strParamName;

        while ( enumParams.hasMoreElements( ) )
        {
            strParamName = enumParams.nextElement( );

            String strParamValue = request.getParameter( strParamName );
            listParams.addItem( strParamName, strParamValue );
        }

        model.put( MARK_PARAM_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_PARAMS_LIST, listParams );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_FORGOT_PASSWORD, locale, model );

        return template.getHtml( );
    }

    public String getResetPassword( HttpServletRequest request )
    {
        // Invalidate a previous session
        HttpSession session = request.getSession( false );

        if ( session != null )
        {
            SessionAttributeCache.removeAttribute( request, SESSION_ATTRIBUTE_USER );
        }

        Map<String, Object> model = new HashMap<>( );

        Locale locale = AdminUserService.getLocale( request );

        Enumeration<String> enumParams = request.getParameterNames( );
        ReferenceList listParams = new ReferenceList( );
        String strParamName;

        while ( enumParams.hasMoreElements( ) )
        {
            strParamName = enumParams.nextElement( );

            String strParamValue = request.getParameter( strParamName );
            listParams.addItem( strParamName, strParamValue );
        }

        model.put( MARK_PARAM_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_PARAMS_LIST, listParams );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_RESET_PASSWORD, locale, model );

        return template.getHtml( );
    }

    /**
     * Returns the view of forgot password form
     *
     * @param request
     *            The request
     * @return The HTML form
     */
    public String getForgotLogin( HttpServletRequest request )
    {
        Map<String, Object> model = new HashMap<>( );

        // Invalidate a previous session
        HttpSession session = request.getSession( );

        if ( session != null )
        {
            SessionAttributeCache.removeAttribute( request, SESSION_ATTRIBUTE_USER );
        }

        Locale locale = AdminUserService.getLocale( request );

        Enumeration<String> enumParams = request.getParameterNames( );
        ReferenceList listParams = new ReferenceList( );
        String strParamName;

        while ( enumParams.hasMoreElements( ) )
        {
            strParamName = enumParams.nextElement( );

            String strParamValue = request.getParameter( strParamName );
            listParams.addItem( strParamName, strParamValue );
        }

        model.put( MARK_PARAM_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_PARAMS_LIST, listParams );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_FORGOT_LOGIN, locale, model );

        return template.getHtml( );
    }

    /**
     * Get the admin contact form
     * 
     * @param request
     *            The Http request
     * @return The HTML form
     */
    public String getFormContact( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );

        // Invalidate a previous session
        HttpSession session = request.getSession( );

        if ( session != null )
        {
            SessionAttributeCache.removeAttribute( request, SESSION_ATTRIBUTE_USER );
        }

        Locale locale = AdminUserService.getLocale( request );

        model.put( MARK_PARAM_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_TOKEN, _securityTokenService.getToken( request, TEMPLATE_ADMIN_FORM_CONTACT ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_FORM_CONTACT, locale, model );

        return template.getHtml( );
    }

    /**
     * Process the login of user
     *
     * @param request
     *            The HTTP Request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     */
    public String doLogin( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( request.getScheme( ).equals( CONSTANT_HTTP ) && AppHTTPSService.isHTTPSSupportEnabled( ) )
        {
            return JSP_URL_ADMIN_LOGIN;
        }
        if ( !_securityTokenService.validate( request, TEMPLATE_ADMIN_LOGIN ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }

        // recovery of the login attributes
        String strAccessCode = request.getParameter( Parameters.ACCESS_CODE );
        String strPassword = request.getParameter( Parameters.PASSWORD );

        if ( strAccessCode == null || strPassword == null )
        {
            // TIME RESISTANT ATTACK
            // Computation time is equal to the time needed by a legitimate user
            strAccessCode = "";
            strPassword = "";
        }

        String strLoginUrl = AdminAuthenticationService.getInstance( ).getLoginPageUrl( );

        try
        {
            AdminAuthenticationService.getInstance( ).loginUser( request, strAccessCode, strPassword );
        }
        catch( AccountLockedException ex )
        {
            // Too many failures: the attempt is refused without being counted as a new failure, so that the lock is not extended
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LOGIN_FAILED, SecurityRefusalLog.REASON_ACCOUNT_LOCKED, null, request, REFUSED_TARGET_LOGIN );
            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_AUTH_FAILURE, strLoginUrl, AdminMessage.TYPE_STOP );
        }
        catch( FailedLoginException ex )
        {
            // the access code typed is not written (it may be a password), nor looked for: the time of the answer would tell whether it exists
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LOGIN_FAILED, SecurityRefusalLog.REASON_INVALID_CREDENTIALS, null, request, REFUSED_TARGET_LOGIN );

            if ( request.getAttribute( UserLog.ATTRIBUTE_FAILURE_LOGGED ) != null )
            {
                // already logged by the authentication module, before the check of the password
                return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_AUTH_FAILURE, strLoginUrl, AdminMessage.TYPE_STOP );
            }

            // Creating a record of connections log
            UserLog userLog = new UserLog( );
            userLog.setAccessCode( strAccessCode );
            userLog.setIpAddress( SecurityUtil.getRealIp( request ) );
            userLog.setDateLogin( new java.sql.Timestamp( new java.util.Date( ).getTime( ) ) );
            userLog.setLoginStatus( UserLog.LOGIN_DENIED ); // will be inserted only if access denied
            UserLogHome.addUserLog( userLog );

            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_AUTH_FAILURE, strLoginUrl, AdminMessage.TYPE_STOP );
        }
        catch( LoginException ex )
        {
            if ( ex.getCause( ) instanceof AccessDeniedException || ex.getCause( ) instanceof UserNotSignedException )
            {
                // the password is right: what is typed is the access code of this account
                SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LOGIN_FAILED, SecurityRefusalLog.REASON_ACCOUNT_NOT_ACTIVE, strAccessCode, request, REFUSED_TARGET_LOGIN );
            }
            else
            {
                // what is typed in the field of the login is not written: it may be a password or an address
                LOGIN_ERRORS.errorWithoutMessages( "login", "A back office login could not be done", ex );
            }

            return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_AUTH_FAILURE, strLoginUrl, AdminMessage.TYPE_STOP );
        }

        UrlItem url;

        AdminUser user = AdminUserHome.findUserByLogin( strAccessCode );

        if ( user.isPasswordReset( ) )
        {
            String strRedirectUrl = AdminMessageService.getMessageUrl( request, Messages.MESSAGE_USER_MUST_CHANGE_PASSWORD,
                    JSP_URL_MODIFY_DEFAULT_USER_PASSOWRD, AdminMessage.TYPE_INFO );
            url = new UrlItem( strRedirectUrl );
        }
        else
        {
            String strNextUrl = AdminAuthenticationService.getInstance( ).getLoginNextUrl( request );

            if ( StringUtils.isNotBlank( strNextUrl ) )
            {
                url = new UrlItem( strNextUrl );
            }
            else
            {
                url = AppPathService.resolveRedirectUrl( request, AppPathService.getAdminMenuUrl( ) );
            }
        }

        return url.getUrl( );
    }

    /**
     * Process the sending to user password
     *
     * @param request
     *            The HTTP Request
     * @return The Jsp URL of the process result
     * @throws Exception
     *             The exception
     */
    public String doForgotPassword( HttpServletRequest request )
    {
        // get mail from user
        String strAccessCode = request.getParameter( Parameters.ACCESS_CODE );
        Locale locale = AdminUserService.getLocale( request );

        if ( StringUtils.isEmpty( strAccessCode ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_URL_ADMIN_FORGOT_PASSWORD );
        }

        // the link of the mail is built from the configuration, never from the host of the request
        String strBaseUrl = AppPathService.getTrustedAdminBaseUrl( request );

        if ( strBaseUrl == null )
        {
            logUntrustedHost( request );

            return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOT_PASSWORD_UNAVAILABLE, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_STOP );
        }

        if ( !registerForgottenRequest( request ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOTTEN_TOO_MANY, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_STOP );
        }

        if ( locale == null )
        {
            locale = LocaleService.getDefault( );
        }

        // the answer does not tell whether the access code exists or has an e-mail address
        AdminUser user = AdminUserHome.findUserByLogin( strAccessCode );

        if ( ( user == null ) || StringUtils.isEmpty( user.getEmail( ) ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_FORGOTTEN_REFUSED, SecurityRefusalLog.REASON_UNKNOWN_ACCOUNT, null, request,
                    REFUSED_TARGET_FORGOTTEN_PASSWORD );

            return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOT_PASSWORD_NOT_FOUND, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_INFO );
        }

        // make password reset token
        Date timestamp = new Date( );
        String strToken = AdminUserService.getUserPasswordResetToken( user, timestamp, request );

        // send password rest token by e-mail
        String strSenderEmail = MailService.getNoReplyEmail( );
        String strEmailSubject = I18nService.getLocalizedString( MESSAGE_EMAIL_SUBJECT, locale );
        HashMap<String, Object> model = new HashMap<>( );
        model.put( MARK_TOKEN, strToken );
        model.put( MARK_TIMESTAMP, timestamp.getTime( ) );
        model.put( MARK_USER_ID, user.getUserId( ) );
        model.put( MARK_LOGIN_URL, strBaseUrl + "jsp/admin/AdminResetPassword.jsp" );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );
        model.put( MARK_SITE_URL, MailService.getSiteUrl( strBaseUrl, false ) );
        Date tokenExpiryDate = new Date(
                timestamp.getTime( ) + ( 1000L * 60 * AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) ) );
        model.put( MARK_RESET_TOKEN_VALIDITY, tokenExpiryDate );
        model.put( MARK_LOCK_RESET_TOKEN_TO_SESSION, AdminUserService.getBooleanSecurityParameter( AdminUserService.DSKEY_LOCK_RESET_TOKEN_TO_SESSION ) );
        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_EMAIL_FORGOT_PASSWORD, locale, model );

        MailService.sendMailHtml( user.getEmail( ), strSenderEmail, strSenderEmail, strEmailSubject, template.getHtml( ) );

        _accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_DOFORGOTPASSWORD, user, null, CONSTANT_BO );

        return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOT_PASSWORD_NOT_FOUND, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_INFO );
    }

    public String doResetPassword( HttpServletRequest request )
    {
        if ( !"POST".equals( request.getMethod( ) ) )
        {
            throw new AppException( "This method should requested via POST" );
        }

        String strUserId = request.getParameter( Parameters.USER_ID );

        if ( !StringUtils.isNumeric( strUserId ) || StringUtils.isBlank( strUserId ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP );
        }

        String strTimestamp = request.getParameter( PARAMETER_TIMESTAMP );

        if ( !StringUtils.isNumeric( strTimestamp ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP );
        }

        String strToken = request.getParameter( PARAMETER_TOKEN );

        if ( StringUtils.isEmpty( strToken ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP );
        }

        String strNewPassword = request.getParameter( Parameters.NEW_PASSWORD );
        String strConfirmNewPassword = request.getParameter( Parameters.CONFIRM_NEW_PASSWORD );

        if ( StringUtils.isEmpty( strNewPassword ) || StringUtils.isEmpty( strConfirmNewPassword ) )
        {
            return AdminMessageService.getMessageUrl( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP );
        }

        if ( !strNewPassword.equals( strConfirmNewPassword ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_CONTROL_PASSWORD_NO_CORRESPONDING, AdminMessage.TYPE_STOP );
        }

        LuteceDefaultAdminUser user = AdminUserHome.findLuteceDefaultAdminUserByPrimaryKey( Integer.parseInt( strUserId ) );

        if ( user == null )
        {
            user = new LuteceDefaultAdminUser( );
        }

        Date timestamp = new Date( Long.valueOf( strTimestamp ) );

        String strSystemToken = AdminUserService.getUserPasswordResetToken( user, timestamp, request );

        if ( !strSystemToken.equals( strToken ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_INVALID_RESET_TOKEN, AdminMessage.TYPE_STOP );
        }

        long lTokenAge = new Date( ).getTime( ) - timestamp.getTime( );

        if ( lTokenAge < 0 || lTokenAge > ( 1000L * 60 * AdminUserService.getIntegerSecurityParameter( AdminUserService.DSKEY_RESET_TOKEN_VALIDITY ) ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_EXPIRED_RESET_TOKEN, AdminMessage.TYPE_STOP );
        }

        String strUrl = AdminUserService.checkPassword( request, strNewPassword, user.getUserId( ) );
        if ( StringUtils.isNotEmpty( strUrl ) )
        {
            return strUrl;
        }

        // all checks are OK. Proceed to password change
        user.setPasswordMaxValidDate( AdminUserService.getPasswordMaxValidDate( ) );
        IPasswordFactory passwordFactory = CDI.current().select( IPasswordFactory.class ).get( );
        user.setPassword( passwordFactory.getPasswordFromCleartext( strNewPassword ) );
        // the user chose this password: no change is asked at the next login
        user.setPasswordReset( Boolean.FALSE );
        AdminUserHome.update( user );
        AdminUserHome.insertNewPasswordInHistory( user.getPassword( ), user.getUserId( ) );

        _accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_DORESETPASSWORD, user, null, CONSTANT_BO );

        return AdminMessageService.getMessageUrl( request, MESSAGE_RESET_PASSORWD_SUCCESS, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_INFO );
    }

    /**
     * Process the sending of the login
     * 
     * @param request
     *            The HTTP Request
     * @return The Jsp URL of the process result
     * @throws Exception
     *             The exception
     */
    public String doForgotLogin( HttpServletRequest request )
    {
        String strEmail = request.getParameter( Parameters.EMAIL );
        Locale locale = AdminUserService.getLocale( request );

        if ( ( strEmail == null ) || strEmail.equals( CONSTANT_EMPTY_STRING ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_URL_ADMIN_FORGOT_LOGIN );
        }

        if ( !AdminUserService.checkEmail( strEmail ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_WRONG_EMAIL_FORMAT, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_URL_ADMIN_FORGOT_LOGIN );
        }

        // the link of the mail is built from the configuration, never from the host of the request
        String strBaseUrl = AppPathService.getTrustedAdminBaseUrl( request );

        if ( strBaseUrl == null )
        {
            logUntrustedHost( request );

            return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOT_LOGIN_UNAVAILABLE, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_STOP );
        }

        if ( !registerForgottenRequest( request ) )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_FORGOTTEN_TOO_MANY, JSP_URL_ADMIN_LOGIN, AdminMessage.TYPE_STOP );
        }

        if ( locale == null )
        {
            locale = LocaleService.getDefault( );
        }

        // the answer does not tell whether the address belongs to an account
        String strAccessCode = AdminUserHome.findUserByEmail( strEmail );

        if ( StringUtils.isEmpty( strAccessCode ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_FORGOTTEN_REFUSED, SecurityRefusalLog.REASON_UNKNOWN_ACCOUNT, null, request,
                    REFUSED_TARGET_FORGOTTEN_LOGIN );

            return AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_FORGOT_LOGIN_SENDING_SUCCESS, AdminMessage.TYPE_INFO,
                    AppPathService.getBaseUrl( request ) + JSP_URL_ADMIN_LOGIN );
        }

        // send access code by e-mail
        String strSenderEmail = MailService.getNoReplyEmail( );
        String strEmailSubject = I18nService.getLocalizedString( MESSAGE_FORGOT_LOGIN_EMAIL_SUBJECT, locale );
        HashMap<String, Object> model = new HashMap<>( );
        model.put( MARK_LOGIN, strAccessCode );
        model.put( MARK_LOGIN_URL, strBaseUrl + AdminAuthenticationService.getInstance( ).getLoginPageUrl( ) );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );
        model.put( MARK_SITE_URL, MailService.getSiteUrl( strBaseUrl, false ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_ADMIN_EMAIL_FORGOT_LOGIN, locale, model );

        MailService.sendMailHtml( strEmail, strSenderEmail, strSenderEmail, strEmailSubject, template.getHtml( ) );

        _accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_DOFORGOTLOGIN, null, strAccessCode, CONSTANT_BO );

        return AdminMessageService.getMessageUrlReturningTo( request, MESSAGE_FORGOT_LOGIN_SENDING_SUCCESS, AdminMessage.TYPE_INFO,
                AppPathService.getBaseUrl( request ) + JSP_URL_ADMIN_LOGIN );
    }

    /**
     * Log a mail refused because no configured url applies to the host of the request
     *
     * @param request
     *            The HTTP Request
     */
    private static void logUntrustedHost( HttpServletRequest request )
    {
        UNTRUSTED_HOSTS.warnWithoutException( "host", "Mail not sent: set lutece.base.url, or list the host " + LoggedName.of( request.getServerName( ) )
                + " in lutece.security.allowedHosts, to build the links of the mails" );
    }

    /**
     * Send the message to the adminsitrator(s)
     * 
     * @param request
     *            The {@link HttpServletRequest}
     * @return an adminMessage
     */
    public String doFormContact( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !_securityTokenService.validate( request, TEMPLATE_ADMIN_FORM_CONTACT ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }

        // Get message, check if empty
        String strMessage = request.getParameter( PARAMETER_MESSAGE );

        if ( ( strMessage == null ) || strMessage.equals( CONSTANT_EMPTY_STRING ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_PATH_ADMIN + JSP_URL_FORM_CONTACT );
        }

        if ( !registerLimitedRequest( LIMIT_FORM_CONTACT + SecurityUtil.getRealIp( request ),
                AppPropertiesService.getPropertyInt( PROPERTY_FORM_CONTACT_MAX_MESSAGES, 3 ),
                AppPropertiesService.getPropertyInt( PROPERTY_FORM_CONTACT_INTERVAL_MINUTES, 60 ) ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LIMIT_REACHED, SecurityRefusalLog.REASON_TOO_MANY_REQUESTS, null, request,
                    REFUSED_TARGET_CONTACT );

            return AdminMessageService.getMessageUrl( request, MESSAGE_FORM_CONTACT_TOO_MANY, AdminAuthenticationService.getInstance( ).getLoginPageUrl( ),
                    AdminMessage.TYPE_STOP );
        }

        Locale locale = AdminUserService.getLocale( request );

        if ( locale == null )
        {
            locale = LocaleService.getDefault( );
        }

        // send mail to admin wich have level
        int nIdLevel = 0;
        String strLevelId = AppPropertiesService.getProperty( PROPERTY_LEVEL, "0" );

        if ( ( strLevelId != null ) && strLevelId.matches( REGEX_ID ) )
        {
            nIdLevel = Integer.parseInt( strLevelId );
        }

        // the message is written as text by the mail template (escaped), one mail per administrator
        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_MESSAGE, strMessage );
        model.put( MARK_SITE_NAME, PortalService.getSiteName( ) );
        String strMail = AppTemplateService.getTemplate( TEMPLATE_ADMIN_EMAIL_FORM_CONTACT, locale, model ).getHtml( );
        String strSenderEmail = MailService.getNoReplyEmail( );
        String strEmailSubject = I18nService.getLocalizedString( MESSAGE_EMAIL_ADMIN_SUBJECT, locale );

        for ( AdminUser adminUser : AdminUserHome.findByLevel( nIdLevel ) )
        {
            if ( StringUtil.checkEmail( adminUser.getEmail( ) ) )
            {
                MailService.sendMailHtml( adminUser.getEmail( ), strSenderEmail, strSenderEmail, strEmailSubject, strMail );
            }
        }

        return AdminMessageService.getMessageUrl( request, MESSAGE_ADMIN_SENDING_SUCCESS, AdminAuthenticationService.getInstance( ).getLoginPageUrl( ),
                AdminMessage.TYPE_INFO );
    }

    /**
     * Records a request limited per client address, unless the maximum number of requests within the interval is reached
     *
     * @param strKey
     *            the kind of request and the client address
     * @param nMax
     *            the maximum number of requests within the interval
     * @param nIntervalMinutes
     *            the interval, in minutes
     * @return true if the request may be processed, false if the limit is reached
     */
    private static boolean registerLimitedRequest( String strKey, int nMax, int nIntervalMinutes )
    {
        long lInterval = 60_000L * nIntervalMinutes;
        long lNow = System.currentTimeMillis( );
        boolean [ ] accepted = new boolean [ 1];

        _mapLimitedRequests.compute( strKey, ( k, dates ) -> {
            Deque<Long> deque = ( dates == null ) ? new ArrayDeque<>( ) : dates;
            while ( !deque.isEmpty( ) && ( deque.peekFirst( ) <= lNow - lInterval ) )
            {
                deque.pollFirst( );
            }
            accepted [0] = deque.size( ) < nMax;
            if ( accepted [0] )
            {
                deque.addLast( lNow );
            }
            return deque.isEmpty( ) ? null : deque;
        } );
        // forget the keys whose requests are all older than the interval (atomic per key)
        for ( String strOtherKey : _mapLimitedRequests.keySet( ) )
        {
            _mapLimitedRequests.computeIfPresent( strOtherKey, ( k, deque ) -> ( deque.peekLast( ) <= lNow - lInterval ) ? null : deque );
        }

        return accepted [0];
    }

    /**
     * Records a forgotten password or access code request (lutece.admin.forgotten.maxRequests, default 5, within
     * lutece.admin.forgotten.intervalMinutes, default 60, per client address, both forms together)
     *
     * @param request
     *            the HTTP request
     * @return true if the request may be processed
     */
    private static boolean registerForgottenRequest( HttpServletRequest request )
    {
        boolean bAccepted = registerLimitedRequest( LIMIT_FORGOTTEN + SecurityUtil.getRealIp( request ),
                AppPropertiesService.getPropertyInt( PROPERTY_FORGOTTEN_MAX_REQUESTS, 5 ),
                AppPropertiesService.getPropertyInt( PROPERTY_FORGOTTEN_INTERVAL_MINUTES, 60 ) );

        if ( !bAccepted )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LIMIT_REACHED, SecurityRefusalLog.REASON_TOO_MANY_REQUESTS, null, request,
                    REFUSED_TARGET_FORGOTTEN );
        }

        return bAccepted;
    }

    /**
     * Process the logout of user
     *
     * @param request
     *            Http request
     * @return The Jsp URL of the process result
     */
    public String doLogout( HttpServletRequest request )
    {
        // Invalidation of the session
        HttpSession session = request.getSession( );

        AdminUser user = AdminAuthenticationService.getInstance( ).getRegisteredUser( request );

        if ( session != null )
        {
            session.invalidate( );
        }

        String strLoginUrl = AdminAuthenticationService.getInstance( ).getLoginPageUrl( );

        // a request without a connected user logs nobody out
        if ( user != null )
        {
            _accessLogService.info( AccessLoggerConstants.EVENT_TYPE_CONNECT, CONSTANT_ACTION_DOLOGOUT, user, null, CONSTANT_BO );
        }

        // The logout Clear-Site-Data header wipes the browser localStorage. Carry the non-sensitive UI preferences
        // (theme mode, read direction) through the redirect so the landing page can re-seed them. Values are
        // strictly whitelisted to avoid injecting anything into the redirect URL.
        UrlItem urlLogoutMessage = new UrlItem( AdminMessageService.getLogoutMessageUrl( request ) );

        String strTheme = request.getParameter( PARAMETER_TABLER_THEME );
        if ( THEME_DARK.equals( strTheme ) || THEME_LIGHT.equals( strTheme ) )
        {
            urlLogoutMessage.addParameter( PARAMETER_TABLER_THEME, strTheme );
        }

        if ( READMODE_RTL.equals( request.getParameter( PARAMETER_BO_READMODE ) ) )
        {
            urlLogoutMessage.addParameter( PARAMETER_BO_READMODE, READMODE_RTL );
        }

        return urlLogoutMessage.getUrl( );
    }
}
