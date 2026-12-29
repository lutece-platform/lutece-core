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
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.portal.business.right.FeatureGroup;
import fr.paris.lutece.portal.business.right.FeatureGroupHome;
import fr.paris.lutece.portal.business.right.Level;
import fr.paris.lutece.portal.business.right.LevelHome;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.web.admin.AdminFeaturesPageJspBean;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.pluginaction.DefaultPluginActionResult;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 *
 * @author closea
 */
@RequestScoped
@Named
public class ExternalFeaturesJspBean extends AdminFeaturesPageJspBean
{
    private static final long serialVersionUID = -5179996626579180810L;
    // Properties
    private static final String PROPERTY_CREATE_EXTERNAL_FEATURE_PAGETITLE = "portal.features.external_features.manage_external_features.pageTitle";
    private static final String PROPERTY_MODIFY_EXTERNAL_FEATURE_PAGETITLE = "portal.features.external_features.manage_external_features.pageTitle";

    // Templates
    private static final String TEMPLATE_CREATE_EXTERNAL_FEATURE = "admin/features/create_external_feature.html";
    private static final String TEMPLATE_MODIFY_EXTERNAL_FEATURE = "admin/features/modify_external_feature.html";

    // Messages
    private static final String MESSAGE_CONFIRM_DELETE = "portal.features.delete_external_feature.confirmDeleteExternalFeature";

    // Parameters
    private static final String PARAMETER_ID_FEATURE_GROUP = "feature_group_id";
    private static final String PARAMETER_ID_EXTERNAL_FEATURE = "external_feature_id";
    private static final String PARAMETER_ID_LEVEL = "level_id";
    private static final String PARAMETER_ORDER_EXTERNAL_FEATURE = "external_feature_order";

    private static final String PARAMETER_ID = "id";

    // JSP
    private static final String JSP_DELETE_EXTERNAL_FEATURE = "jsp/admin/features/DoRemoveExternalFeature.jsp";
    private static final String JSP_CREATE_EXTERNAL_FEATURE = "jsp/admin/features/CreateExternalFeature.jsp";

    // Rights
    public static final String RIGHT_EXTERNAL_FEATURES_MANAGEMENT = "CORE_FEATURES_MANAGEMENT";

    // Markers
    private static final String MARK_EXTERNAL_FEATURE = "external_feature";
    private static final String MARK_FEATURES_GROUPS_REFERENCE_LIST = "features_groups_labels_list";
    private static final String MARK_RIGHT_LEVELS_REFERENCE_LIST = "right_levels_labels_list";

    private static final String ANCHOR_ADMIN_DASHBOARDS = "external_features";

    public String getCreateExternalFeature( HttpServletRequest request )
    {
        setPageTitleProperty( PROPERTY_CREATE_EXTERNAL_FEATURE_PAGETITLE );

        Map<String, Object> model = new HashMap<>( );

        Collection<FeatureGroup> featureGroups = FeatureGroupHome.getFeatureGroupsList( );
        ReferenceList featureGroupsReferenceList = new ReferenceList( );
        for ( FeatureGroup featureGroup : featureGroups )
        {
            featureGroup.setLocale( getUser( ).getLocale( ) );
            featureGroupsReferenceList.add( featureGroup.getReferenceItem( ) );
        }
        model.put( MARK_FEATURES_GROUPS_REFERENCE_LIST, featureGroupsReferenceList );

        Collection<Level> rightLevels = LevelHome.getLevelsList( );
        ReferenceList rightLevelsReferenceList = new ReferenceList( );
        for ( Level rightLevel : rightLevels )
        {
            rightLevelsReferenceList.add( rightLevel.getReferenceItem( ) );
        }
        model.put( MARK_RIGHT_LEVELS_REFERENCE_LIST, rightLevelsReferenceList );
        model.put( SecurityTokenService.MARK_TOKEN, getSecurityTokenService( ).getToken( request, TEMPLATE_CREATE_EXTERNAL_FEATURE ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_CREATE_EXTERNAL_FEATURE, getLocale( ), model );

        return getAdminPage( template.getHtml( ) );
    }

    public String doCreateExternalFeature( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_CREATE_EXTERNAL_FEATURE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        Right externalFeature = new Right( );
        populate( externalFeature, request );

        String strReturnUrl = AppPathService.getBaseUrl( request ) + JSP_CREATE_EXTERNAL_FEATURE;

        // Mandatory fields
        if ( StringUtils.isEmpty( externalFeature.getId( ) ) || StringUtils.isEmpty( externalFeature.getNameKey( ) )
                || StringUtils.isEmpty( externalFeature.getUrl( ) ) || StringUtils.isEmpty( externalFeature.getDescriptionKey( ) ) )
        {
            return AdminMessageService.getMessageUrlReturningTo( request, Messages.MANDATORY_FIELDS, AdminMessage.TYPE_STOP, strReturnUrl );
        }
        if ( RightHome.findByPrimaryKey( externalFeature.getId( ) ) != null )
        {
            return getInvalidEntryUrl( request, PARAMETER_ID, strReturnUrl );
        }

        String strInvalidParameter = getInvalidFeatureGroupOrLevel( request );

        if ( strInvalidParameter != null )
        {
            return getInvalidEntryUrl( request, strInvalidParameter, strReturnUrl );
        }

        String strInvalidUrl = getInvalidUrlField( externalFeature );
        if ( strInvalidUrl != null )
        {
            return getInvalidEntryUrl( request, strInvalidUrl );
        }

        externalFeature.setFeatureGroup( FeatureGroupHome.findByPrimaryKey( request.getParameter( PARAMETER_ID_FEATURE_GROUP ) ).getId( ) );
        externalFeature.setExternalFeature( true );
        externalFeature.setLevel( Integer.parseInt( request.getParameter( PARAMETER_ID_LEVEL ) ) );

        RightHome.create( externalFeature );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.createExternalFeature", Map.of( "feature", externalFeature.getId( ), "group", String.valueOf( externalFeature.getFeatureGroup( ) ), "level", externalFeature.getLevel( ) ) );
        return getAdminDashboardsUrl( request, ANCHOR_ADMIN_DASHBOARDS );
    }

    public String getRemoveExternalFeature( HttpServletRequest request )
    {

        String strExternalFeatureId = request.getParameter( PARAMETER_ID_EXTERNAL_FEATURE );

        Right externalFeature = RightHome.findByPrimaryKey( strExternalFeatureId );

        if ( externalFeature == null || !externalFeature.isExternalFeature( ) )
        {
            return getInvalidExternalFeatureUrl( request );
        }

        externalFeature.setLocale( getUser( ).getLocale( ) );

        Object [ ] messageArgs = {
                externalFeature.getName( )
        };

        Map<String, Object> parameters = new HashMap<>( );
        parameters.put( PARAMETER_ID_EXTERNAL_FEATURE, strExternalFeatureId );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, getSecurityTokenService( ).getToken( request, JSP_DELETE_EXTERNAL_FEATURE ) );

        return AdminMessageService.getMessageUrl( request, MESSAGE_CONFIRM_DELETE, messageArgs, null, JSP_DELETE_EXTERNAL_FEATURE, "",
                AdminMessage.TYPE_CONFIRMATION, parameters );
    }

    public String doRemoveExternalFeature( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, JSP_DELETE_EXTERNAL_FEATURE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strExternalFeatureId = request.getParameter( PARAMETER_ID_EXTERNAL_FEATURE );

        if ( !isExternalFeature( strExternalFeatureId ) )
        {
            return getInvalidExternalFeatureUrl( request );
        }

        RightHome.remove( strExternalFeatureId );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.removeExternalFeature", Map.of( "feature", strExternalFeatureId ) );

        return getAdminDashboardsUrl( request, ANCHOR_ADMIN_DASHBOARDS );
    }

    public DefaultPluginActionResult getModifyExternalFeature( HttpServletRequest request )
    {
        DefaultPluginActionResult result = new DefaultPluginActionResult( );

        String strExternalFeatureId = request.getParameter( PARAMETER_ID_EXTERNAL_FEATURE );
        Right externalFeature = RightHome.findByPrimaryKey( strExternalFeatureId );

        if ( externalFeature == null || !externalFeature.isExternalFeature( ) )
        {
            result.setRedirect( getInvalidExternalFeatureUrl( request ) );

            return result;
        }

        setPageTitleProperty( PROPERTY_MODIFY_EXTERNAL_FEATURE_PAGETITLE );
        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_EXTERNAL_FEATURE, externalFeature );

        Collection<FeatureGroup> featureGroups = FeatureGroupHome.getFeatureGroupsList( );
        ReferenceList featureGroupsReferenceList = new ReferenceList( );
        for ( FeatureGroup featureGroup : featureGroups )
        {
            featureGroup.setLocale( getUser( ).getLocale( ) );
            featureGroupsReferenceList.add( featureGroup.getReferenceItem( ) );
        }
        model.put( MARK_FEATURES_GROUPS_REFERENCE_LIST, featureGroupsReferenceList );

        Collection<Level> rightLevels = LevelHome.getLevelsList( );
        ReferenceList rightLevelsReferenceList = new ReferenceList( );
        for ( Level rightLevel : rightLevels )
        {
            rightLevelsReferenceList.add( rightLevel.getReferenceItem( ) );
        }
        model.put( MARK_RIGHT_LEVELS_REFERENCE_LIST, rightLevelsReferenceList );
        model.put( SecurityTokenService.MARK_TOKEN, getSecurityTokenService( ).getToken( request, TEMPLATE_MODIFY_EXTERNAL_FEATURE ) );

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_MODIFY_EXTERNAL_FEATURE, getLocale( ), model );
        result.setHtmlContent( getAdminPage( template.getHtml( ) ) );

        return result;
    }

    public String doModifyExternalFeature( HttpServletRequest request ) throws AccessDeniedException
    {
        if ( !getSecurityTokenService( ).validate( request, TEMPLATE_MODIFY_EXTERNAL_FEATURE ) )
        {
            throw new AccessDeniedException( ERROR_INVALID_TOKEN );
        }
        String strIdExternalFeature = request.getParameter( PARAMETER_ID_EXTERNAL_FEATURE );

        if ( !isExternalFeature( strIdExternalFeature ) )
        {
            return getInvalidExternalFeatureUrl( request );
        }

        String strOrder = request.getParameter( PARAMETER_ORDER_EXTERNAL_FEATURE );
        String strInvalidParameter = isNumber( strOrder ) ? getInvalidFeatureGroupOrLevel( request ) : PARAMETER_ORDER_EXTERNAL_FEATURE;

        if ( strInvalidParameter != null )
        {
            return getInvalidEntryUrl( request, strInvalidParameter, getAdminDashboardsUrl( request, ANCHOR_ADMIN_DASHBOARDS ) );
        }

        int nIdOrder = Integer.parseInt( strOrder );

        Right externalFeature = new Right( );
        populate( externalFeature, request );

        String strInvalidUrl = getInvalidUrlField( externalFeature );
        if ( strInvalidUrl != null )
        {
            return getInvalidEntryUrl( request, strInvalidUrl );
        }

        externalFeature.setId( strIdExternalFeature );
        externalFeature.setFeatureGroup( FeatureGroupHome.findByPrimaryKey( request.getParameter( PARAMETER_ID_FEATURE_GROUP ) ).getId( ) );
        externalFeature.setExternalFeature( true );
        externalFeature.setOrder( nIdOrder );
        externalFeature.setLevel( Integer.parseInt( request.getParameter( PARAMETER_ID_LEVEL ) ) );

        RightHome.update( externalFeature );
        logAdminAction( AccessLoggerConstants.EVENT_TYPE_RIGHTS, "lutece.admin.modifyExternalFeature", Map.of( "feature", externalFeature.getId( ), "group", String.valueOf( externalFeature.getFeatureGroup( ) ), "level", externalFeature.getLevel( ) ) );

        // update this right for user if he or she already have it
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( user.checkRight( externalFeature.getId( ) ) )
        {
            user.updateRight( externalFeature );
        }

        return getAdminDashboardsUrl( request, ANCHOR_ADMIN_DASHBOARDS );
    }

    /**
     * Returns the URL of the message telling that the requested external feature does not exist
     *
     * @param request
     *            The HTTP request
     * @return the URL of the message
     */
    private String getInvalidExternalFeatureUrl( HttpServletRequest request )
    {
        return getInvalidEntryUrl( request, PARAMETER_ID_EXTERNAL_FEATURE );
    }

    private static String getInvalidEntryUrl( HttpServletRequest request, String strField )
    {
        return AdminMessageService.getMessageUrl( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                strField
        }, AdminMessage.TYPE_STOP );
    }

    /**
     * The URLs of an external feature are written in links of the back office menu and documentation: only web URLs (http, https) and
     * relative URLs are accepted, never a script URL
     *
     * @param externalFeature
     *            the external feature posted
     * @return the name of the first invalid URL field, or null if they are all valid
     */
    static String getInvalidUrlField( Right externalFeature )
    {
        if ( !isWebOrRelativeUrl( externalFeature.getUrl( ) ) )
        {
            return "url";
        }
        if ( !isWebOrRelativeUrl( externalFeature.getDocumentationUrl( ) ) )
        {
            return "documentationUrl";
        }
        if ( !isWebOrRelativeUrl( externalFeature.getIconUrl( ) ) )
        {
            return "iconUrl";
        }
        return null;
    }

    /**
     * @param strUrl
     *            an URL, may be empty
     * @return true if the URL is empty, relative, or uses the http or https scheme
     */
    static boolean isWebOrRelativeUrl( String strUrl )
    {
        if ( strUrl == null || strUrl.isBlank( ) )
        {
            return true;
        }

        // the browsers ignore the leading spaces and control characters, and the tabs and line breaks inside the scheme
        String strCompact = strUrl.replaceAll( "[\\x00-\\x20]", "" ).toLowerCase( java.util.Locale.ROOT );
        int nColon = strCompact.indexOf( ':' );
        int nSlash = strCompact.indexOf( '/' );
        int nQuery = strCompact.indexOf( '?' );
        int nHash = strCompact.indexOf( '#' );
        boolean bHasScheme = nColon >= 0 && ( nSlash < 0 || nColon < nSlash ) && ( nQuery < 0 || nColon < nQuery ) && ( nHash < 0 || nColon < nHash );

        return !bHasScheme || strCompact.startsWith( "http:" ) || strCompact.startsWith( "https:" );
    }

    /**
     * Returns the URL of the message telling that a posted value is invalid
     *
     * @param request
     *            The HTTP request
     * @param strParameter
     *            the name of the invalid parameter
     * @param strReturnUrl
     *            the URL the message leads to when there is no page to go back to
     * @return the URL of the message
     */
    private static String getInvalidEntryUrl( HttpServletRequest request, String strParameter, String strReturnUrl )
    {
        return AdminMessageService.getMessageUrlReturningTo( request, Messages.MESSAGE_INVALID_ENTRY, new Object [ ] {
                strParameter
        }, AdminMessage.TYPE_STOP, strReturnUrl );
    }

    /**
     * Checks the feature group and the level posted for an external feature
     *
     * @param request
     *            The HTTP request
     * @return the name of the first invalid parameter, or null when the feature group exists and the level is a number
     */
    private static String getInvalidFeatureGroupOrLevel( HttpServletRequest request )
    {
        if ( FeatureGroupHome.findByPrimaryKey( request.getParameter( PARAMETER_ID_FEATURE_GROUP ) ) == null )
        {
            return PARAMETER_ID_FEATURE_GROUP;
        }
        if ( !isNumber( request.getParameter( PARAMETER_ID_LEVEL ) ) )
        {
            return PARAMETER_ID_LEVEL;
        }

        return null;
    }

    /**
     * Tells whether a posted value can be parsed as an integer
     *
     * @param strValue
     *            the posted value
     * @return true if the value is an integer
     */
    private static boolean isNumber( String strValue )
    {
        try
        {
            Integer.parseInt( strValue );

            return true;
        }
        catch( NumberFormatException e )
        {
            return false;
        }
    }

    /**
     * Tells whether an identifier designates an existing external feature
     *
     * @param strExternalFeatureId
     *            The identifier of the right
     * @return true if the right exists and is an external feature
     */
    private boolean isExternalFeature( String strExternalFeatureId )
    {
        Right right = RightHome.findByPrimaryKey( strExternalFeatureId );

        return right != null && right.isExternalFeature( );
    }
}
