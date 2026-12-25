<%@ page errorPage="../ErrorPage.jsp" %>

<%@page import="fr.paris.lutece.portal.business.user.AdminUser"%>
<%@page import="fr.paris.lutece.portal.service.admin.AdminUserService"%>
<%@page import="fr.paris.lutece.portal.web.insert.InsertServiceSelectorJspBean"%>
<%
	// The editors ask for this list for every user: without the right the list is empty, this is not a refused access
	AdminUser user = AdminUserService.getAdminUser( request );
	if ( user == null || user.checkRight( InsertServiceSelectorJspBean.RIGHT_MANAGE_LINK_SERVICE ) )
	{
%>

${ insertServiceSelectorJspBean.init( pageContext.request, InsertServiceSelectorJspBean.RIGHT_MANAGE_LINK_SERVICE ) }
${ insertServiceSelectorJspBean.getServicesListPage( pageContext.request ) }
<%
	}
%>
