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
package fr.paris.lutece.portal.web.portlet;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.portlet.AliasPortlet;
import fr.paris.lutece.portal.business.portlet.AliasPortletHome;
import fr.paris.lutece.portal.business.portlet.Portlet;
import fr.paris.lutece.portal.business.portlet.PortletHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.web.constants.Messages;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * AliasPortletJspBean Test Class
 */
public class AliasPortletJspBeanTest extends LuteceTestCase
{
    private static final String MESSAGE_PORTLET_TYPE_NOT_FOUND = "portal.site.message.portletTypeNotFound";
    private static final String MESSAGE_PORTLET_NOT_FOUND = "portal.site.message.portletNotFound";

    @Inject
    private AliasPortletJspBean _bean;

    @Test
    public void testGetCreateWithoutPortletType( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );

        String strHtml = _bean.getCreate( request );

        assertTrue( strHtml.contains( I18nService.getLocalizedString( MESSAGE_PORTLET_TYPE_NOT_FOUND, AdminUserService.getLocale( request ) ) ) );
        assertFalse( strHtml.contains( "form-portlet" ) );
    }

    @Inject
    private ISecurityTokenService _securityTokenService;

    private AliasPortlet createAlias( String strName, int nAliasId )
    {
        AliasPortlet alias = new AliasPortlet( );
        alias.setName( strName );
        alias.setPageId( PortalService.getRootPageId( ) );
        alias.setColumn( 1 );
        alias.setOrder( 1 );
        alias.setAliasId( nAliasId );
        alias.setRole( Page.ROLE_NONE );
        // a target of alias must accept aliases
        alias.setAcceptAlias( 1 );
        AliasPortletHome.getInstance( ).create( alias );

        return alias;
    }

    private MockHttpServletRequest newRequest( AliasPortlet target, String strName, int nPageId ) throws AccessDeniedException
    {
        return newRequest( target, strName, nPageId, siteManager( ) );
    }

    /**
     * @return a user holding the delivered role all_site_manager (PAGE and PORTLET_TYPE permissions)
     */
    private static AdminUser siteManager( )
    {
        AdminUser user = new AdminUser( );
        user.setRoles( java.util.Map.of( "all_site_manager", new fr.paris.lutece.portal.business.rbac.RBACRole( "all_site_manager", "all_site_manager" ) ) );
        return user;
    }

    private MockHttpServletRequest newRequest( AliasPortlet target, String strName, int nPageId, AdminUser user ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );
        request.setParameter( "portlet_name", strName );
        request.setParameter( "order", "1" );
        request.setParameter( "column", "1" );
        request.setParameter( "accept_alias", "0" );
        request.setParameter( Parameters.DISPLAY_PORTLET_TITLE, "0" );
        request.setParameter( "alias_id", Integer.toString( target.getId( ) ) );
        request.setParameter( "page_id", Integer.toString( nPageId ) );

        return request;
    }

    /**
     * The creation and the modification of an alias portlet need the token of the common form; the modification stores the page, the role
     * and the devices of the form
     */
    @Test
    public void testCreateAndModifyCheckTheTokenAndStoreTheCommonData( ) throws AccessDeniedException
    {
        AliasPortlet target = createAlias( "junit alias target", 0 );
        AliasPortlet alias = createAlias( "junit alias", target.getId( ) );
        Page page = new Page( );
        page.setParentPageId( PortalService.getRootPageId( ) );
        page.setName( "junit alias page" );
        PageHome.create( page );

        try
        {
            // creation without token: refused
            MockHttpServletRequest request = newRequest( target, "junit alias created", PortalService.getRootPageId( ) );
            _bean.doCreate( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.USER_ACCESS_DENIED, Locale.FRENCH ), message.getText( Locale.FRENCH ) );

            // modification without token: refused, nothing changed
            request = newRequest( target, "junit alias modified", page.getId( ) );
            request.setParameter( "portlet_id", Integer.toString( alias.getId( ) ) );
            _bean.doModify( request );
            message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( I18nService.getLocalizedString( Messages.USER_ACCESS_DENIED, Locale.FRENCH ), message.getText( Locale.FRENCH ) );
            assertEquals( "junit alias", PortletHome.findByPrimaryKey( alias.getId( ) ).getName( ) );

            // modification with the token of the modification form: the page, the role and the devices are stored
            request = newRequest( target, "junit alias modified", page.getId( ) );
            request.setParameter( "portlet_id", Integer.toString( alias.getId( ) ) );
            request.setParameter( Parameters.ROLE, "junit_role" );
            request.setParameter( Parameters.DISPLAY_ON_SMALL_DEVICE, "1" );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _securityTokenService.getToken( request, "admin/portlet/modify_portlet.html" ) );
            _bean.doModify( request );

            Portlet stored = PortletHome.findByPrimaryKey( alias.getId( ) );
            assertEquals( "junit alias modified", stored.getName( ) );
            assertEquals( page.getId( ), stored.getPageId( ) );
            assertEquals( "junit_role", stored.getRole( ) );
            assertEquals( Portlet.FLAG_DISPLAY_ON_SMALL_DEVICE, stored.getDeviceDisplayFlags( ) );
        }
        finally
        {
            AliasPortletHome.getInstance( ).remove( alias );
            AliasPortletHome.getInstance( ).remove( target );
            PageHome.remove( page.getId( ) );
        }
    }

    /**
     * An alias portlet is created or moved only on a page in the perimeter of the user (PAGE VIEW on its authorization node), and with
     * the permission on the alias portlet type
     */
    @Test
    public void testCreateAndModifyNeedThePagePermission( ) throws AccessDeniedException
    {
        AliasPortlet target = createAlias( "junit alias target", 0 );
        AliasPortlet alias = createAlias( "junit alias", target.getId( ) );
        Page page = new Page( );
        page.setParentPageId( PortalService.getRootPageId( ) );
        page.setName( "junit alias protected page" );
        // a page is read with its template (join): the template of the root page
        page.setPageTemplateId( PageHome.findByPrimaryKey( PortalService.getRootPageId( ) ).getPageTemplateId( ) );
        PageHome.create( page );
        // the page is its own authorization node: the role all_site_manager covers it (PAGE *), a role without PAGE does not
        PageHome.updateAuthorizationNode( page.getId( ), page.getId( ) );
        String strRole = "junit_portlet_types_only";
        fr.paris.lutece.portal.business.rbac.RBAC rbac = new fr.paris.lutece.portal.business.rbac.RBAC( );
        rbac.setResourceTypeKey( fr.paris.lutece.portal.business.portlet.PortletType.RESOURCE_TYPE );
        rbac.setResourceId( fr.paris.lutece.portal.business.rbac.RBAC.WILDCARD_RESOURCES_ID );
        rbac.setPermissionKey( fr.paris.lutece.portal.business.rbac.RBAC.WILDCARD_PERMISSIONS_KEY );
        rbac.setRoleKey( strRole );
        fr.paris.lutece.portal.business.rbac.RBACHome.create( rbac );
        AdminUser portletManager = new AdminUser( );
        portletManager.setRoles( java.util.Map.of( strRole, new fr.paris.lutece.portal.business.rbac.RBACRole( strRole, strRole ) ) );

        try
        {
            // creation on the protected page by a user holding the portlet types only: refused, nothing created
            int nBefore = PortletHome.findByType( "ALIAS_PORTLET" ).size( );
            MockHttpServletRequest request = newRequest( target, "junit alias denied", page.getId( ), portletManager );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _securityTokenService.getToken( request, "admin/portlet/create_portlet.html" ) );
            _bean.doCreate( request );
            assertAccessDenied( request, "creation on a page out of the perimeter" );
            assertEquals( nBefore, PortletHome.findByType( "ALIAS_PORTLET" ).size( ), "no alias created" );

            // moving the alias to the protected page: refused, the alias stays on its page
            request = newRequest( target, "junit alias moved", page.getId( ), portletManager );
            request.setParameter( "portlet_id", Integer.toString( alias.getId( ) ) );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _securityTokenService.getToken( request, "admin/portlet/modify_portlet.html" ) );
            _bean.doModify( request );
            assertAccessDenied( request, "move to a page out of the perimeter" );
            assertEquals( PortalService.getRootPageId( ), PortletHome.findByPrimaryKey( alias.getId( ) ).getPageId( ), "alias not moved" );

            // creation by a user holding the page but not the alias portlet type: refused
            AdminUser pageManager = new AdminUser( );
            request = newRequest( target, "junit alias denied", PortalService.getRootPageId( ), pageManager );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _securityTokenService.getToken( request, "admin/portlet/create_portlet.html" ) );
            _bean.doCreate( request );
            assertAccessDenied( request, "creation without the alias portlet type" );
            assertEquals( nBefore, PortletHome.findByType( "ALIAS_PORTLET" ).size( ), "no alias created" );
        }
        finally
        {
            fr.paris.lutece.portal.business.rbac.RBACHome.removeForRoleKey( strRole );
            AliasPortletHome.getInstance( ).remove( alias );
            AliasPortletHome.getInstance( ).remove( target );
            PageHome.remove( page.getId( ) );
        }
    }

    private static void assertAccessDenied( MockHttpServletRequest request, String strCase )
    {
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message, strCase );
        assertEquals( I18nService.getLocalizedString( Messages.USER_ACCESS_DENIED, Locale.FRENCH ), message.getText( Locale.FRENCH ), strCase );
    }

    /**
     * An alias is refused for a target that does not accept aliases
     */
    @Test
    public void testTargetRefusingAliasesRefused( ) throws AccessDeniedException
    {
        AliasPortlet target = createAlias( "junit alias target refusing", 0 );
        target.setAcceptAlias( 0 );
        target.update( );
        try
        {
            int nBefore = PortletHome.findByType( "ALIAS_PORTLET" ).size( );
            MockHttpServletRequest request = newRequest( target, "junit alias denied", PortalService.getRootPageId( ) );
            request.setParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _securityTokenService.getToken( request, "admin/portlet/create_portlet.html" ) );
            _bean.doCreate( request );
            assertAccessDenied( request, "target refusing aliases" );
            assertEquals( nBefore, PortletHome.findByType( "ALIAS_PORTLET" ).size( ), "no alias created" );
        }
        finally
        {
            AliasPortletHome.getInstance( ).remove( target );
        }
    }

    /**
     * The modification form of an alias portlet opened without a portlet, with an id that is not a number or with a portlet
     * that does not exist tells that the portlet does not exist instead of failing
     */
    @Test
    public void testGetModifyWithoutOrUnknownPortlet( ) throws AccessDeniedException
    {
        for ( String strPortletId : new String [ ] {
                null, "abc", "-12345"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );
            if ( strPortletId != null )
            {
                request.addParameter( "portlet_id", strPortletId );
            }
            _bean.init( request, AliasPortletJspBean.RIGHT_MANAGE_ADMIN_SITE );

            String strHtml = _bean.getModify( request );

            assertTrue( strHtml.contains( I18nService.getLocalizedString( MESSAGE_PORTLET_NOT_FOUND, AdminUserService.getLocale( request ) ) ),
                    "portlet_id " + strPortletId );
            assertFalse( strHtml.contains( "form-portlet" ) );
        }
    }
}
