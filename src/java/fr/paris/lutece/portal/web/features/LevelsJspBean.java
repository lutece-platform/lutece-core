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
package fr.paris.lutece.portal.web.features;

import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import fr.paris.lutece.portal.business.right.Level;
import fr.paris.lutece.portal.business.right.LevelHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.web.admin.AdminFeaturesPageJspBean;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.portal.web.pluginaction.DefaultPluginActionResult;

/**
 * This class provides the user interface to manage levels features ( manage, create, modify )
 */
@RequestScoped
@Named
public class LevelsJspBean extends AdminFeaturesPageJspBean
{
    private static final long serialVersionUID = 5513182604869973362L;

    // Right
    public static final String RIGHT_MANAGE_LEVELS = "CORE_LEVEL_RIGHT_MANAGEMENT";

    // Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_CREATE_LEVEL = "portal.features.create_level.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_MODIFY_LEVEL = "portal.features.modify_level.pageTitle";

    // Messages
    private static final String MESSAGE_LEVEL_ALREADY_EXISTS = "portal.features.message.levelAlreadyExists";

    // Markers
    private static final String MARK_LEVEL = "level";
    private static final String MARK_LEVEL_ID = "level_id";

    // Templates files path
    private static final String TEMPLATE_CREATE_LEVEL = "admin/features/create_level.html";
    private static final String TEMPLATE_MODIFY_LEVEL = "admin/features/modify_level.html";

    private static final String ANCHOR_RIGHT_LEVELS = "right_levels";
    private static final String JSP_CREATE_LEVEL = "jsp/admin/features/CreateLevel.jsp";
    private static final String JSP_MODIFY_LEVEL = "jsp/admin/features/ModifyLevel.jsp";

    /**
     * Returns the level form of creation
     *
     * @param request
     *            The Http request
     * @return the html code of the level
     */
    public String getCreateLevel( HttpServletRequest request )
    {
        setPageTitleProperty( PROPERTY_PAGE_TITLE_CREATE_LEVEL );

        Map<String, Object> model = new HashMap<>( );
        model.put( SecurityTokenService.MARK_TOKEN, getSecurityTokenService( ).getToken( request, TEMPLATE_CREATE_LEVEL ) );
        model.put( MARK_LEVEL_ID, LevelHome.newPrimaryKey() );
        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_CREATE_LEVEL, getLocale( ), model );

        return getAdminPage( template.getHtml( ) );
    }

    /**
     * Processes the creation form of a new level by recovering the parameters in the http request
     *
     * @param request
     *            the http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doCreateLevel( HttpServletRequest request ) throws AccessDeniedException
    {
        String strName = request.getParameter( Parameters.LEVEL_NAME );
        String strId = request.getParameter( Parameters.LEVEL_ID );
        
        // Mandatory fields
        if ( StringUtils.isEmpty( strId ) || StringUtils.isEmpty( strName ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_CREATE_LEVEL );
        }
        if ( !StringUtils.isNumeric( strId ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    strId
            }, AdminMessage.TYPE_STOP, AppPathService.getBaseUrl( request ) + JSP_CREATE_LEVEL );
        }
        if ( LevelHome.findByPrimaryKey( Integer.parseInt( strId ) ) != null )
        {
            return AdminMessageService.getMessageUrl( request, MESSAGE_LEVEL_ALREADY_EXISTS, AdminMessage.TYPE_STOP );
        }
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_CREATE_LEVEL ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        Level level = new Level( );
        level.setName( strName );
        level.setId( Integer.parseInt( strId ) );
        LevelHome.create( level );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.createLevel", Map.of( "level", level.getId( ) ) );

        // If the process is successfull, redirects towards the theme view
        return getAdminDashboardsUrl( request, ANCHOR_RIGHT_LEVELS );
    }

    /**
     * Returns the level form of update
     *
     * @param request
     *            The Http request
     * @return the html code of the level form, or the URL of the levels list when the level does not exist
     */
    public DefaultPluginActionResult getModifyLevel( HttpServletRequest request )
    {
        DefaultPluginActionResult result = new DefaultPluginActionResult( );
        setPageTitleProperty( PROPERTY_PAGE_TITLE_MODIFY_LEVEL );

        String strId = request.getParameter( Parameters.LEVEL_ID );

        Level level = LevelHome.findByPrimaryKey( NumberUtils.toInt( strId, -1 ) );

        if ( level == null )
        {
            result.setRedirect( getAdminDashboardsUrl( request, ANCHOR_RIGHT_LEVELS ) );

            return result;
        }

        HashMap<String, Object> model = new HashMap<>( );
        model.put( MARK_LEVEL, level );
        model.put( SecurityTokenService.MARK_TOKEN, getSecurityTokenService( ).getToken( request, TEMPLATE_MODIFY_LEVEL ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_MODIFY_LEVEL, getLocale( ), model );
        result.setHtmlContent( getAdminPage( template.getHtml( ) ) );

        return result;
    }

    /**
     * Processes the updating form of a level whose new parameters are stored in the http request
     *
     * @param request
     *            The http request
     * @return The Jsp URL of the process result
     * @throws AccessDeniedException
     *             if the security token is invalid
     */
    public String doModifyLevel( HttpServletRequest request ) throws AccessDeniedException
    {
        String strId = request.getParameter( Parameters.LEVEL_ID );
        String strName = request.getParameter( Parameters.LEVEL_NAME );

        // Mandatory fields
        if ( StringUtils.isEmpty( strName ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP,
                    AppPathService.getBaseUrl( request ) + JSP_MODIFY_LEVEL + "?" + Parameters.LEVEL_ID + "=" + NumberUtils.toInt( strId ) );
        }
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_MODIFY_LEVEL ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }

        Level level = LevelHome.findByPrimaryKey( NumberUtils.toInt( strId, -1 ) );

        if ( level == null )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                    Parameters.LEVEL_ID
            }, AdminMessage.TYPE_STOP, getAdminDashboardsUrl( request, ANCHOR_RIGHT_LEVELS ) );
        }

        level.setName( strName );
        LevelHome.update( level );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.modifyLevel", Map.of( "level", level.getId( ) ) );

        // If the process is successfull, redirects towards the level management page
        return getAdminDashboardsUrl( request, ANCHOR_RIGHT_LEVELS );
    }
}
