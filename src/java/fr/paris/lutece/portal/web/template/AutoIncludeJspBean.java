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
package fr.paris.lutece.portal.web.template;

import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import java.util.Map;
import fr.paris.lutece.portal.service.template.CommonsService;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.web.admin.AdminMenuJspBean;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 * This class provides the user interface to manage AutoInclude features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageAutoIncludes.jsp", controllerPath = "jsp/admin/templates/", right = "CORE_TEMPLATES_AUTO_INCLUDES_MANAGEMENT", securityTokenEnabled = true )
public class AutoIncludeJspBean extends MVCAdminJspBean
{
    private static final long serialVersionUID = 3045411044102177294L;

    // Rights
    public static final String RIGHT_MANAGEAUTOINCLUDES = "CORE_TEMPLATES_AUTO_INCLUDES_MANAGEMENT";

    // Parameters
    private static final String PARAMETER_COMMONS_KEY = "commons_key";

    // Actions
    public static final String ACTION_ACTIVATE = "activate";

    // Infos
    private static final String INFO_COMMONS_ACTIVATE = "portal.templates.info.commons.activated";

    private static final String ANCHOR_ADMIN_DASHBOARDS = "autoincludes";

    /**
     * Activate a commons include
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the form to manage autoincludes
     */
    @Action( ACTION_ACTIVATE )
    public String doActivateCommonsInclude( HttpServletRequest request )
    {
        String strCommonsIncludeKey = request.getParameter( PARAMETER_COMMONS_KEY );
        String strPreviousKey = CommonsService.getCurrentCommonsKey( );
        CommonsService.activateCommons( strCommonsIncludeKey );
        String strCurrentKey = CommonsService.getCurrentCommonsKey( );

        // an unknown key changes nothing
        if ( ( strCurrentKey != null ) && !strCurrentKey.equals( strPreviousKey ) )
        {
            logAdminAction( AccessLoggerConstants.EVENT_TYPE_MODIFY, "lutece.admin.activateCommonsInclude", Map.of( "commons", strCurrentKey ) );
        }

        AdminMenuJspBean.resetAdminStylesheets( );
        addInfo( INFO_COMMONS_ACTIVATE, getLocale( ) );

        return redirect( request, getAdminDashboardsUrl( request, ANCHOR_ADMIN_DASHBOARDS ) );
    }

}
