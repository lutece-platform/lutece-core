<%@page import="fr.paris.lutece.util.sql.TransactionManager"%>
<%@page import="fr.paris.lutece.portal.service.admin.PasswordResetException"%>
<%@ page isErrorPage="true" %>
<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
<%@ page import="fr.paris.lutece.portal.web.constants.Messages" %>
<%@ page import="fr.paris.lutece.portal.service.admin.AdminAuthenticationService" %>
<%@ page import="fr.paris.lutece.portal.service.admin.AdminUserService" %>
<%@ page import="java.util.Locale" %>
<%@ page import="fr.paris.lutece.portal.service.util.*" %>
<%@ page import="fr.paris.lutece.portal.service.message.AdminMessageService" %>
<%@ page import="fr.paris.lutece.portal.service.message.AdminMessage" %>
<%@ page import="fr.paris.lutece.portal.service.i18n.I18nService" %>
<%@ page import="fr.paris.lutece.portal.service.portal.PortalService" %>
<%@ page import="fr.paris.lutece.portal.web.l10n.LocaleService" %>
<%@ page pageEncoding="UTF-8" %>
<%@ page import="org.apache.commons.lang3.StringUtils" %>

<%@ page buffer="1024kb"%>
<%@ page autoFlush="false"%>
<%!
	private final static String JSP_URL_MODIFY_DEFAULT_USER_PASSWORD = "jsp/admin/user/ModifyDefaultUserPassword.jsp";

    private final static String PROPERTY_ADMIN_HOME_LABEL = "portal.util.error.page.buttonAdminHomeLabel";
	private final static String PROPERTY_DEBUG = "error.page.debug";
	private final static String PROPERTY_DEBUG_DEFAULT = "false";
	private final static String PROPERTY_MESSAGE = "portal.util.error.page.message";
	private final static String PROPERTY_DETAIL = "portal.util.error.page.message.details";
	private final static String PROPERTY_CONTACT_ADMIN = "portal.util.error.page.message.contact_admin";
	private final static String PROPERTY_MESSAGE_SORRY = "portal.util.error.page.message.sorry";
	private final static String PROPERTY_MESSAGE_ERROR = "portal.util.error.page.message_error";
	private final static String PROPERTY_MESSAGE_STACK = "portal.util.error.page.message.stack_trace";
	private final static String PROPERTY_HOME = "portal.site.page_home.label";
	private final static String PROPERTY_SITE_MAP = "portal.site.site_map.pathLabel";
    private final static String PROPERTY_XPAGE_CONTACT = "portal.site.page_menu_tools.xpage.contact";
	private final static String PROPERTY_CREDITS = "portal.site.portal_footer.labelCredits";
	private final static String PROPERTY_WINDOW = "portal.site.portal_footer.newWindow";
	private final static String PROPERTY_LABELMADEBY = "portal.site.portal_footer.labelMadeBy";
	private final static String PROPERTY_LABELPORTAL = "portal.site.portal_footer.labelPortal";
	private final static String PROPERTY_TITLE = "portal.util.error.page.title";

%>
<%
	// Page requested directly, not for an error: nothing to show
	if ( exception == null && request.getAttribute( jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE ) == null && !response.isCommitted( ) )
	{
		response.sendRedirect( AppPathService.getBaseUrl( request ) + AppPathService.getAdminMenuUrl( ) );
		return;
	}
	// An error sent without exception (sendError) gives no exception to the page
	Throwable cause = ( exception != null ) ? exception.getCause( ) : null;
	TransactionManager.rollBackEveryTransaction( cause );
	// The language of the administrator, the one of the back office pages; used down to the footer, outside the error branch
	Locale locale = AdminUserService.getLocale( request );
	// The error is wrapped when the bean is called by an EL expression, not when it is called by a scriptlet
	Throwable error = ( exception instanceof fr.paris.lutece.portal.service.admin.AccessDeniedException || exception instanceof PasswordResetException )
			? exception : cause;
    if( error instanceof fr.paris.lutece.portal.service.admin.AccessDeniedException )
    {
    	// a refusal is not a server error: one line in lutece.security, without stack trace
    	fr.paris.lutece.portal.service.admin.AdminAccessDeniedLog.log( request, error );
        if ( AdminAuthenticationService.getInstance( ).getRegisteredUser( request ) == null )
        {
			String strLoginUrl = AdminAuthenticationService.getInstance( ).getLoginPageUrl( );
			if ( StringUtils.isBlank( strLoginUrl ) )
			{
				strLoginUrl =  AppPathService.getAdminMenuUrl( );
			}
            response.sendRedirect( AdminMessageService.getMessageUrl( request, Messages.MESSAGE_USER_SESSION_EXPIRED,
					strLoginUrl, AdminMessage.TYPE_WARNING ) );
        }
        else
        {
            response.sendRedirect( AdminMessageService.getMessageUrl( request , Messages.USER_ACCESS_DENIED , AdminMessage.TYPE_STOP ) );
        }
    }
    else if ( error instanceof fr.paris.lutece.portal.service.admin.PasswordResetException )
    {
        String strRedirectUrl = AdminMessageService.getMessageUrl( request,
                Messages.MESSAGE_USER_MUST_CHANGE_PASSWORD, JSP_URL_MODIFY_DEFAULT_USER_PASSWORD,
                AdminMessage.TYPE_ERROR );
				response.sendRedirect( strRedirectUrl );
        //response.sendRedirect( AppPathService.getBaseUrl( request ) + JSP_URL_MODIFY_DEFAULT_USER_PASSWORD );
    }
    else
    {
		String strBase = AppPathService.getBaseUrl( request );
		// An error page, not a page of the site: the status says so, while the response is still open
		if ( !response.isCommitted( ) )
		{
			response.setStatus( HttpServletResponse.SC_INTERNAL_SERVER_ERROR );
		}
%>
<!DOCTYPE html>
<html lang="<%= locale.getLanguage() %>" dir="ltr">
<head>
<base href="<%= StringEscapeUtils.escapeHtml4( strBase ) %>">
<title><%= StringEscapeUtils.escapeHtml4( PortalService.getSiteName(  ) ) %> - Administration</title>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<!-- Styles -->
<%= PortalService.getAdminCssLinks() %>
<link rel="shortcut icon" href="<%= StringEscapeUtils.escapeHtml4( strBase ) %>favicon.ico">
<!-- Apply the user's stored theme mode before first paint -->
<script>
(function () {
	const localTheme = localStorage.getItem('lutece-tabler-theme');
	if( localTheme !== null ){
		document.documentElement.dataset.bsTheme = localTheme;
	}
	if( localStorage.getItem('lutece-bo-readmode') === 'rtl' ){
		document.documentElement.setAttribute('dir','rtl');
	}
})();
</script>
</head>
<body>
<script>
if( document.getElementById('navbar-menu') != null ){
	document.getElementById('navbar-menu').remove()
	document.getElementById('main-nav').remove()
	document.documentElement.classList.remove('loading');
}
document.documentElement.classList.add('loaded');
</script>
<div class="container">
<!-- container -->
	<div class="row">
		<div class="col">
			<div class="card mt-3" style="height: 80vh;">
				<div class="card-body d-flex align-items-center justify-content-center h-100">
					<div class="alert alert-danger" role="alert">
                      <div class="alert-icon">
                        <!-- Download SVG icon from http://tabler.io/icons/icon/alert-circle -->
                        <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="icon alert-icon icon-2">
                          <path d="M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0"></path>
                          <path d="M12 8v4"></path>
                          <path d="M12 16h.01"></path>
                        </svg>
                      </div>
                      <div>
                        <h3 class="alert-heading"><%= I18nService.getLocalizedString( PROPERTY_TITLE, locale ) %></h3>
                        <div class="alert-description">
                        <%
							// the exception of the page may be the error report of the server, whose stack trace is null when there is no
							// exception: the error of the application is resolved and logged without ever giving the logger a throwable it cannot format
							Throwable applicationException = fr.paris.lutece.portal.web.util.ErrorPageUtil.logError( request, exception );
							if( AppPropertiesService.getProperty( PROPERTY_DEBUG , PROPERTY_DEBUG_DEFAULT ).equalsIgnoreCase( "true" ))
							{
							%>
							<p class="fw-bold fs-3">
								<%
								Throwable shownException = ( applicationException != null ) ? applicationException : exception;
								String strErrorMessage = ( shownException == null ) ? I18nService.getLocalizedString( PROPERTY_MESSAGE, locale )
										: ( shownException.getMessage() != null ) ? shownException.getMessage() : shownException.toString();
								%>
								<%= StringEscapeUtils.escapeHtml4( strErrorMessage ) %>
							</p>
							<details>
  								<summary>
								<%= I18nService.getLocalizedString(PROPERTY_DETAIL, locale ) %>
								</summary>
								<pre>
									<code>
<%
java.io.CharArrayWriter cw = new java.io.CharArrayWriter();
java.io.PrintWriter pw = new java.io.PrintWriter(cw,true);
if ( shownException != null && shownException.getStackTrace( ) != null ) { shownException.printStackTrace(pw); }
out.println( StringEscapeUtils.escapeHtml4( cw.toString() ) );
%>
									</code>
								</pre>
								<p class="text-center">
									<a class="btn btn-outline-primary" href="<%= StringEscapeUtils.escapeHtml4( AppPathService.getBaseUrl( request ) ) %>jsp/site/Portal.jsp">
										<%= I18nService.getLocalizedString(PROPERTY_HOME, locale ) %>
									</a>
								</p>
							</details>
							<%
								
								} else {
							%>
							<p><%= I18nService.getLocalizedString(PROPERTY_MESSAGE, locale ) %></p>
							<p class="text-center">
								<a class="btn btn-outline-primary" href="<%= AppPathService.getAdminMenuUrl() %>">
									<%= I18nService.getLocalizedString(PROPERTY_ADMIN_HOME_LABEL, locale ) %>
								</a>
							</p>
						<%
							}
						} // end else access denied
						%>
                        </div>
                      </div>
                    </div>
				</div>
			</div>
		</div>
	</div>
</div>
<!--  BEGIN FOOTER  -->
<footer class="footer footer-transparent d-print-none">
    <div class="container-xl">
        <div class="row text-center align-items-center flex-row-reverse">
            <div class="col-lg-auto ms-lg-auto">
            <ul class="list-inline list-inline-dots mb-0">
                <li class="list-inline-item"><a href="https://lutece.paris.fr/support/jsp/site/Portal.jsp?page=wiki" class="nav-link">Documentation</a></li>
                <li class="list-inline-item"><a href="https://github.com/lutece-platform/" target="_blank" class="link-secondary" rel="noopener">Source code</a></li>
            </ul>
            </div>
            <div class="col-12 col-lg-auto mt-3 mt-lg-0">
            <ul class="list-inline list-inline-dots mb-0">
                <li class="list-inline-item">
                    <a class="nav-link d-flex align-items-center" href="https://lutece.paris.fr" target="lutece" title="<%= I18nService.getLocalizedString(PROPERTY_LABELPORTAL, locale ) %>">
                        <span class="me-2"></span>
                        <img src="<%= StringEscapeUtils.escapeHtml4( AppPathService.getBaseUrl( request ) ) %>themes/admin/shared/images/poweredby.svg" style="height:15px" class="img-fluid theme-invert" alt="<%= I18nService.getLocalizedString(PROPERTY_LABELMADEBY, locale ) %>">
                        <span class="visually-hidden">LUTECE</span>
                    </a>
                </li>
            </ul>
            </div>
        </div>
    </div>
</footer>
<!--  END FOOTER  -->
<!-- Included JS Files -->
<!-- Le javascript
    ================================================== -->
<!-- Placed at the end of the document so the pages load faster -->
<script>
document.addEventListener('DOMContentLoaded', function() {
	const stackMsg = document.getElementById('stackMsg');
	
	if ( stackMsg  != null ) { 
		// Initially hide the stack trace
		stackMsg.style.display = 'none';

		const btnStack = document.getElementById('btnStack');
		if ( btnStack == null ) { return; }
		
		// Toggle stack trace visibility on button click
		btnStack.addEventListener( 'click', function(e) {
			e.preventDefault();
			if ( stackMsg.style.display === 'none' ) {
				stackMsg.style.display = 'block';
			} else {
				stackMsg.style.display = 'none';
			}
		});
	}
});
</script>
</body>
</html>
