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
package fr.paris.lutece.portal.web;

import fr.paris.lutece.portal.service.content.ContentPostProcessorService;
import fr.paris.lutece.portal.service.content.ContentService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.init.AppInfo;
import fr.paris.lutece.portal.service.init.AppInit;
import fr.paris.lutece.portal.service.message.ISiteMessageHandler;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.portal.ThemesService;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.service.security.UserNotSignedException;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.constants.Markers;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.util.ErrorPageUtil;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.http.SecurityUtil;
import fr.paris.lutece.util.url.UrlItem;


import java.io.UnsupportedEncodingException;

import java.net.URLEncoder;

import java.util.Enumeration;
import java.util.HashMap;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * This class provides the methods to display the page of the site
 */
@ApplicationScoped
@Named
public class PortalJspBean
{
    private static final Logger LOGGER = LogManager.getLogger( );
    public static final int MODE_HTML = 0;
    public static final int MODE_ADMIN = 1;
    private static final String TEMPLATE_PAGE_ERROR404 = "skin/site/page_error404.html";
    private static final String TEMPLATE_PAGE_ERROR500 = "skin/site/page_error500.html";
    private static final String TEMPLATE_POPUP_CREDITS = "skin/site/popup_credits.html";
    private static final String TEMPLATE_POPUP_LEGAL_INFO = "skin/site/popup_legal_info.html";
    private static final String TEMPLATE_STARTUP_FAILURE = "skin/site/startup_failure.html";
    private static final String PROPERTY_INFOS_CNIL = "lutece.legal.infos";
    private static final String ATTRIBUTE_LOGIN_NEXT_URL = "luteceLoginNextUrl";
    // Maximum length (in characters) of a request parameter value kept in the login next url stored in session.
    // Parameters whose value is longer are excluded to bound the next url size (avoids bloated sessions and 414 URI Too Long on redirect).
    private static final String PROPERTY_LOGIN_NEXT_URL_PARAM_MAX_LENGTH = "lutece.security.loginNextUrl.paramMaxLength";
    private static final int DEFAULT_LOGIN_NEXT_URL_PARAM_MAX_LENGTH = 255;
    private static final String ATTRIBUTE_UPLOAD_FILTER_SITE_NEXT_URL = "uploadFilterSiteNextUrl";
    private static final String MARK_PORTAL_DOMAIN = "portal_domain";
    private static final String MARK_ADDRESS_INFOS_CNIL = "confidentiality_info";
    private static final String MARK_APP_VERSION = "app_version";
    private static final String MARK_FAILURE_MESSAGE = "failure_message";
    private static final String MARK_FAILURE_DETAILS = "failure_details";
    private static final String MARK_ERROR_CAUSE = "error_cause";
    private static final String MARK_THEME = "theme";
    private static final String PROPERTY_PAGE_TITLE_ERROR404 = "portal.util.error404.title";
    private static final String PROPERTY_PAGE_TITLE_ERROR400 = "portal.util.error400.title";
    private static final String TEMPLATE_PAGE_ERROR400 = "skin/site/page_error400.html";
    private static final String PROPERTY_PAGE_TITLE_ERROR405 = "portal.util.error405.title";
    private static final String TEMPLATE_PAGE_ERROR405 = "skin/site/page_error405.html";
    private static final String PROPERTY_PAGE_TITLE_ERROR403 = "portal.util.error403.title";
    private static final String TEMPLATE_PAGE_ERROR403 = "skin/site/page_error403.html";
    private static final String PROPERTY_PAGE_TITLE_ERROR429 = "portal.util.error429.title";
    private static final String TEMPLATE_PAGE_ERROR429 = "skin/site/page_error429.html";
    private static final String MARK_BACK_URL = "back_url";
    private static final String HEADER_REFERER = "Referer";
    private static final String PATH_ADMIN = "/jsp/admin/";
    private static final String PROPERTY_PAGE_TITLE_CREDITS = "portal.site.popup_credits.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_LEGAL_INFO = "portal.site.popup_legal_info.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_STARTUP_FAILURE = "portal.util.startup.failure.title";
    private static final String PROPERTY_PAGE_TITLE_ERROR500 = "portal.util.error500.title";
    private static final String PROPERTY_DEBUG = "error.page.debug";
    // the stack trace is shown only when the property asks for it explicitly
    private static final String PROPERTY_DEBUG_DEFAULT = "false";
    
    @Inject
    private ISiteMessageHandler _handler;

    /**
     * Returns the content of a page according to the parameters found in the http request. One distinguishes article, page and xpage and the mode.
     *
     * @param request
     *            The http request
     * @return the html code for the display of a page of a site
     * @throws UserNotSignedException
     *             The UserNotSignedException
     * @throws SiteMessageException
     *             occurs when a site message need to be displayed
     */
    public String getContent( HttpServletRequest request ) throws UserNotSignedException, SiteMessageException
    {
        return getContent( request, MODE_HTML );
    }

    /**
     * Returns the content of a page according to the parameters found in the http request. One distinguishes article, page and xpage and the mode.
     *
     * @param request
     *            The http request
     * @param nMode
     *            The mode (normal or administration)
     * @return the html code for the display of a page of a site
     * @throws UserNotSignedException
     *             The UserNotSignedException
     * @throws SiteMessageException
     *             occurs when a site message need to be displayed
     */
    public String getContent( HttpServletRequest request, int nMode ) throws UserNotSignedException, SiteMessageException
    {
        if ( !AppInit.isWebappSuccessfullyLoaded( ) )
        {
            return getStartUpFailurePage( request );
        }

        // Try to register the user in case of external authentication
        if ( SecurityService.isAuthenticationEnable( ) )
        {
            try
            {
                if ( SecurityService.getInstance( ).isExternalAuthentication( ) && !SecurityService.getInstance( ).isMultiAuthenticationSupported( ) )
                {
                    SecurityService.getInstance( ).getRemoteUser( request );
                }
                else
                {
                    LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );

                    // no checks are needed if the user is already registered
                    // if multiauthentication is supported, then when have to check remote user
                    // before other check
                    if ( user == null && SecurityService.getInstance( ).isMultiAuthenticationSupported( ) )
                    {

                        // getRemoteUser needs to be checked before any check so the user is registered
                        // getRemoteUser throws an exception if no user found, but here we have to
                        // bypass this exception to display login page.
                        SecurityService.getInstance( ).getRemoteUser( request );
                    }
                }
            }
            catch( UserNotSignedException unse )
            {
                // nothing to do,Leave LuteceAuthenticationFilter testing if the access to the
                // content requires authentication
            }
        }

        // Search the content service invoked and call its getPage method
        ContentService cs = PortalService.getInvokedContentService( request );

        String strContent = ( cs != null ) ? cs.getPage( request, nMode ) : PortalService.getDefaultPage( request, nMode );

        if ( ContentPostProcessorService.hasProcessor( ) )
        {
            strContent = ContentPostProcessorService.process( request, strContent );
        }

        return strContent;
    }

    /**
     * Returns the content of a page according to the parameters found in the http request. One distinguishes article, page and xpage and the mode.
     *
     * @param request
     *            The http request
     * @return the html code for the display of a page of a site
     *
     */
    public String getSiteMessageContent( HttpServletRequest request )
    {
        return getSiteMessageContent( request, MODE_HTML );
    }

    /**
     * Returns the content of a page according to the parameters found in the http request. One distinguishes article, page and xpage and the mode.
     *
     * @param request
     *            The http request
     * @param nMode
     *            The mode (normal or administration)
     * @return the html code for the display of a page of a site
     *
     */
    public String getSiteMessageContent( HttpServletRequest request, int nMode )
    {
        String strContent = null;

        if ( !AppInit.isWebappSuccessfullyLoaded( ) )
        {
            return getStartUpFailurePage( request );
        }

        if ( _handler.hasMessage( request ) )
        {
            strContent = _handler.getPage( request, nMode );
        }

        return strContent;
    }

    /**
     * @return true if the error pages show the causes of the errors (property error.page.debug set to true, false by default)
     */
    private static boolean isDebugMode( )
    {
        return AppPropertiesService.getProperty( PROPERTY_DEBUG, PROPERTY_DEBUG_DEFAULT ).equalsIgnoreCase( "true" );
    }

    /**
     * Returns the code for the popup of the credits
     * 
     * @param request
     *            The HTTP request
     * @return the html code for the popup credits
     */
    public String getStartUpFailurePage( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        // the cause of the failure is in the log; it is shown to the visitors only in debug mode
        if ( isDebugMode( ) )
        {
            model.put( MARK_FAILURE_MESSAGE, AppInit.getLoadingFailureCause( ) );
            model.put( MARK_FAILURE_DETAILS, AppInit.getLoadingFailureDetails( ) );
        }
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_STARTUP_FAILURE, request.getLocale( ) ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_STARTUP_FAILURE, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the code for the popup of the credits
     *
     * @param request
     *            The Http Request
     * @return the html code for the popup credits
     */
    public String getCredits( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( MARK_APP_VERSION, AppInfo.getVersion( ) );
        model.put( MARK_PORTAL_DOMAIN, PortalService.getSiteName( ) );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_CREDITS, request.getLocale( ) ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_POPUP_CREDITS, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the code for the popup of the legal infos
     *
     * @param request
     *            The Http Request
     * @return the html code for the legal infos
     */
    public String getLegalInfos( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( MARK_ADDRESS_INFOS_CNIL, AppPropertiesService.getProperty( PROPERTY_INFOS_CNIL ) );
        model.put( MARK_PORTAL_DOMAIN, PortalService.getSiteName( ) );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_LEGAL_INFO, request.getLocale( ) ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_POPUP_LEGAL_INFO, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the 404 Error page
     * 
     * @param request
     *            The HTTP request
     * @return The page
     */
    public String getError404Page( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR404, request.getLocale( ) ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR404, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the 400 Error page, displayed when a request does not hold a value the page needs.
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    public String getError400Page( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR400, request.getLocale( ) ) );
        model.put( MARK_BACK_URL, getError405BackUrl( request ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR400, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the 405 Error page, displayed when an operation is requested by a link (GET) instead of a button (POST).
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    public String getError405Page( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR405, request.getLocale( ) ) );
        model.put( MARK_BACK_URL, getError405BackUrl( request ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR405, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the 429 Error page, displayed when too many large requests came from the same client in a short time (DOS Guard).
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    public String getError429Page( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR429, request.getLocale( ) ) );
        model.put( MARK_BACK_URL, getError405BackUrl( request ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR429, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Returns the 403 Error page, displayed when an operation is sent without its security token, or with an expired one.
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    public String getError403Page( HttpServletRequest request )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR403, request.getLocale( ) ) );
        model.put( MARK_BACK_URL, getError405BackUrl( request ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR403, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Gets the back link of the 405 Error page: the referring page when it belongs to the site, the back office home for a back office request, the
     * site home otherwise.
     *
     * @param request
     *            The HTTP request
     * @return The back url
     */
    private String getError405BackUrl( HttpServletRequest request )
    {
        String strBaseUrl = AppPathService.getBaseUrl( request );
        String strReferer = request.getHeader( HEADER_REFERER );
        if ( strReferer != null && strBaseUrl != null && strReferer.startsWith( strBaseUrl ) )
        {
            return strReferer;
        }
        Object requestUri = request.getAttribute( RequestDispatcher.ERROR_REQUEST_URI );
        if ( requestUri != null && requestUri.toString( ).contains( PATH_ADMIN ) )
        {
            return AppPathService.getAdminMenuUrl( );
        }
        return strBaseUrl;
    }

    /**
     * Returns the 500 Error page
     * 
     * @param request
     *            The HTTP request
     * @param exception
     *            The Exception
     * @return The page
     */
    public String getError500Page( HttpServletRequest request, Throwable exception )
    {
        // a status below 500 sent without exception (sendError) and without error page of its own is not an error of the application
        Object status = request.getAttribute( RequestDispatcher.ERROR_STATUS_CODE );
        if ( status instanceof Integer && (Integer) status < HttpServletResponse.SC_INTERNAL_SERVER_ERROR )
        {
            LOGGER.debug( "Error page : status {} for {}", status,
                    SecurityUtil.logForgingProtect( String.valueOf( request.getAttribute( RequestDispatcher.ERROR_REQUEST_URI ) ) ) );
            return getError500Page( request, (String) null );
        }

        // the exception of the page may be the error report of the server, whose stack trace is null when there is no exception: the error
        // of the application is resolved and logged without ever giving the logger a throwable it cannot format
        Throwable applicationException = ErrorPageUtil.logError( request, exception );

        if ( applicationException == null )
        {
            return getError500Page( request, (String) null );
        }

        String strCause = null;

        if ( isDebugMode( ) )
        {
            strCause = applicationException.getMessage( );

            if ( applicationException.getCause( ) != null )
            {
                strCause += applicationException.getCause( ).getMessage( );
            }
        }

        return getError500Page( request, strCause );
    }

    /**
     * Returns the 500 Error page
     * 
     * @param request
     *            The HTTP request
     * @param strCause
     *            The message
     * @return The page
     */
    public String getError500Page( HttpServletRequest request, String strCause )
    {
        HashMap<String, Object> model = new HashMap<>( );
        fillPageModel( request, model );
        model.put( Markers.PAGE_TITLE, I18nService.getLocalizedString( PROPERTY_PAGE_TITLE_ERROR500, request.getLocale( ) ) );
        model.put( MARK_ERROR_CAUSE, strCause );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_PAGE_ERROR500, request.getLocale( ), model );

        return template.getHtml( );
    }

    /**
     * Fill the model'map with commons values
     * 
     * @param request
     *            The HTTP request
     * @param model
     *            The map containing the model
     */
    private static void fillPageModel( HttpServletRequest request, HashMap<String, Object> model )
    {
        model.put( Markers.BASE_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_THEME, ThemesService.getGlobalThemeObject( ) );
    }

    /**
     * This method is called by Portal.jsp when it caught an UserNotSignedException. It gives the login url and stores in the session the url asked
     * 
     * @param request
     *            The HTTP request
     * @return The login page URL
     * @since v1.1
     */
    public static String redirectLogin( HttpServletRequest request )
    {
        String strNextUrl = request.getRequestURI( );
        UrlItem url = new UrlItem( strNextUrl );
        Enumeration<String> enumParams = request.getParameterNames( );
        int nParamMaxLength = AppPropertiesService.getPropertyInt( PROPERTY_LOGIN_NEXT_URL_PARAM_MAX_LENGTH,
                DEFAULT_LOGIN_NEXT_URL_PARAM_MAX_LENGTH );

        while ( enumParams.hasMoreElements( ) )
        {
            String strParamName = enumParams.nextElement( );
            String strParamValue = request.getParameter( strParamName );

            // Exclude oversized parameter values to bound the next url stored in session
            // ( prevents session bloat and 414 URI Too Long when the next url is replayed as a GET redirect ).
            if ( ( strParamValue != null ) && ( strParamValue.length( ) > nParamMaxLength ) )
            {
                LOGGER.debug( "Login next url : parameter '{}' excluded ( value length {} exceeds {} )", strParamName,
                        strParamValue.length( ), nParamMaxLength );
                continue;
            }

            try
            {
                url.addParameter( strParamName, URLEncoder.encode( strParamValue, "UTF-8" ) );
            }
            catch( UnsupportedEncodingException ex )
            {
                LOGGER.error( "Redirection error while encoding URL", ex );
            }
        }

        HttpSession session = request.getSession( true );
        session.setAttribute( ATTRIBUTE_LOGIN_NEXT_URL, url.getUrl( ) );

        String strRedirect = SecurityService.getInstance( ).getLoginPageUrl( );

        return AppPathService.getAbsoluteUrl( request, strRedirect );
    }

    /**
     * Returns the url (asked before login) to redirect after login
     * 
     * @param request
     *            The Http request
     * @return The url asked before login
     * @since v1.1
     */
    public static String getLoginNextUrl( HttpServletRequest request )
    {
        HttpSession session = request.getSession( );
        return (String) session.getAttribute( ATTRIBUTE_LOGIN_NEXT_URL );
    }

    /**
     * Set the upload filter site next url
     * 
     * @param request
     *            the HTTP request
     */
    public static void setUploadFilterSiteNextUrl( HttpServletRequest request )
    {
        String strNextUrl = request.getRequestURI( );
        UrlItem url = new UrlItem( strNextUrl );
        Enumeration<String> enumParams = request.getParameterNames( );

        while ( enumParams.hasMoreElements( ) )
        {
            String strParamName = enumParams.nextElement( );
            url.addParameter( strParamName, request.getParameter( strParamName ) );
        }

        HttpSession session = request.getSession( true );
        session.setAttribute( ATTRIBUTE_UPLOAD_FILTER_SITE_NEXT_URL, url.getUrl( ) );
    }

    /**
     * Get the upload filter site next url
     * 
     * @param request
     *            the HTTP request
     * @return the next url
     */
    public static String getUploadFilterSiteNextUrl( HttpServletRequest request )
    {
        HttpSession session = request.getSession( );
        return (String) session.getAttribute( ATTRIBUTE_UPLOAD_FILTER_SITE_NEXT_URL );
    }

    /**
     * Remove the upload filter next url from the session
     * 
     * @param request
     *            the HTTP request
     */
    public static void removeUploadFilterSiteNextUrl( HttpServletRequest request )
    {
        HttpSession session = request.getSession( );
        session.removeAttribute( ATTRIBUTE_UPLOAD_FILTER_SITE_NEXT_URL );
    }

}
