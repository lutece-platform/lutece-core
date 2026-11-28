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
package fr.paris.lutece.portal.web.admin;

import java.io.IOException;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.api.user.UserRole;
import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.page.PageHome;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.style.PageTemplateHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.portlet.PortletType;
import fr.paris.lutece.portal.business.right.Right;
import fr.paris.lutece.portal.business.right.RightHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.PasswordResetException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.page.IPageService;
import fr.paris.lutece.portal.service.page.PageResourceIdService;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.portlet.PortletResourceIdService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.web.constants.Parameters;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockMultipartItem;
import fr.paris.lutece.test.mocks.TemporaryMultipartItemFactory;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import jakarta.inject.Inject;

public class AdminPageJspBeanTest extends LuteceTestCase
{
    private String _randomPageName;
    private Page _page;
    private AdminUser _adminUser;
    @Inject
    private AdminPageJspBean _bean;
    @Inject 
    private IPageService pageService;
    @Inject 
    private ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        _randomPageName = "page" + new SecureRandom( ).nextLong( );
        _page = new Page( );
        _page.setParentPageId( PortalService.getRootPageId( ) );
        _page.setPageTemplateId( PageTemplateHome.getPageTemplatesList( ).get( 0 ).getId( ) );
        _page.setName( _randomPageName );
        _page.setDescription( _randomPageName );
        _page.setMetaKeywords( "" );
        _page.setMetaDescription( "" );
        _page.setNodeStatus( 1 );
        _page.setDateUpdate( new Timestamp( new java.util.Date( ).getTime( ) ) );
        _page.setDisplayDateUpdate( true );
        _page.setIsManualDateUpdate( true );
        pageService.createPage( _page );
        _adminUser = getAdminUser( );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        if ( _page != null )
        {
            try
            {
                Collection<Page> children = PageHome.getChildPages( _page.getId( ) );
                children.stream( ).forEach( page -> pageService.removePage( page.getId( ) ) );
                pageService.removePage( _page.getId( ) );
            }
            finally
            {
            }
        }
        removeUser( _adminUser );
    }

    private AdminUser getAdminUser( )
    {
        String strRoleKey = "ROLE_" + new BigInteger( 40, new SecureRandom( ) ).toString( 32 );
        RBAC rbac = new RBAC( );
        rbac.setResourceTypeKey( Page.RESOURCE_TYPE );
        rbac.setPermissionKey( PageResourceIdService.PERMISSION_MANAGE );
        rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        rbac.setRoleKey( strRoleKey );
        RBACHome.create( rbac );
        RBACRole role = new RBACRole( );
        role.setKey( strRoleKey );
        role.setDescription( strRoleKey );
        AdminUser user = new AdminUser( );
        Map<String, RBACRole> roles = new HashMap<>( );
        roles.put( strRoleKey, role );
        user.setRoles( roles );
        return user;
    }

    /**
     * Register a user with the right of the site administration in the request and the bean
     */
    private void loginUser( MockHttpServletRequest request, AdminUser user ) throws AccessDeniedException
    {
        AdminUserUtils.registerAdminUserWithRight( request, user, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
    }

    /**
     * Remove objects persisted with the test user
     * 
     * @param user
     *            the test user
     */
    private void removeUser( AdminUser user )
    {
        Map<String, UserRole> roles = user.getUserRoles( );
        for ( String roleKey : roles.keySet( ) )
        {
            RBACHome.removeForRoleKey( roleKey );
        }
    }
    @Test
    public void testGetRemovePageNoArgs( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        _bean.getRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testGetRemovePageNotANumber( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PAGE_ID, "foo" );
        _bean.getRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testGetRemovePageNotExisting( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( 314159265 ) );
        _bean.getRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testGetRemovePage( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
        _bean.getRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertNotNull( message.getRequestParameters( ).get( SecurityTokenService.PARAMETER_TOKEN ) );
        assertEquals( AdminMessage.TYPE_CONFIRMATION, message.getType( ) );
        ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
        for ( ReferenceItem lang : listLanguages )
        {
            assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( _randomPageName ) );
        }
    }
    @Test
    public void testDoRemovePageNoArgs( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        _bean.doRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testDoRemovePageNotANumber( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        request.addParameter( Parameters.PAGE_ID, "foo" );
        _bean.doRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testDoRemovePageNotExisting( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( 314159265 ) );
        _bean.doRemovePage( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_ERROR, message.getType( ) );
    }
    @Test
    public void testDoRemovePageWithChild( ) throws AccessDeniedException
    {
        String childPageName = _randomPageName + "-child";
        Page childPage = null;
        try
        {
            childPage = new Page( );
            childPage.setParentPageId( _page.getId( ) );
            childPage.setPageTemplateId( PageTemplateHome.getPageTemplatesList( ).get( 0 ).getId( ) );
            childPage.setName( childPageName );
            pageService.createPage( childPage );
            MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
            request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
            _bean.doRemovePage( request );
            AdminMessage message = AdminMessageService.getMessage( request );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
            for ( ReferenceItem lang : listLanguages )
            {
                assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( _randomPageName ) );
            }
        }
        finally
        {
            if ( childPage != null )
            {
                try
                {
                    pageService.removePage( childPage.getId( ) );
                }
                finally
                {
                }
            }
        }
    }
    @Test
    public void testDoRemovePage( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePage.jsp" ) );
        _bean.doRemovePage( request );
        assertFalse( PageHome.checkPageExist( _page.getId( ) ) );
    }
    @Test
    public void testDoRemovePageNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
        try
        {
            _bean.doRemovePage( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( PageHome.checkPageExist( _page.getId( ) ) );
        }
    }
    @Test
    public void testDoRemovePageInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
        request.addParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePage.jsp" ) + "b" );
        try
        {
            _bean.doRemovePage( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( PageHome.checkPageExist( _page.getId( ) ) );
        }
    }
    @Test
    public void testGetAdminPageBlockProperty( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, _adminUser, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        request.addParameter( "param_block", "2" );
        String html = _bean.getAdminPage( request );
        assertNotNull( html );
    }
    @Test
    public void testDoModifyPage( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        String descriptionMod = _page.getDescription( ) + "_mod";
        assertEquals( _randomPageName, _page.getDescription( ) );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                descriptionMod
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );
        _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNull( message );
        Page page = PageHome.findByPrimaryKey( _page.getId( ) );
        assertEquals( descriptionMod, page.getDescription( ) );
    }
    @Test
    public void testDoModifyPageWithoutPermission( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserWithPermissions( Page.RESOURCE_TYPE, PageResourceIdService.PERMISSION_VIEW );
        PageHome.updateAuthorizationNode( _page.getId( ), _page.getId( ) );
        try
        {
            loginUser( request, user );
            Map<String, String [ ]> parameters = new HashMap<>( );
            parameters.put( Parameters.PAGE_ID, new String [ ] {
                    Integer.toString( _page.getId( ) )
            } );
            parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                    _page.getDescription( ) + "_mod"
            } );
            parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                    Integer.toString( _page.getPageTemplateId( ) )
            } );
            parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                    _page.getMetaKeywords( )
            } );
            parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                    _page.getMetaDescription( )
            } );
            parameters.put( "node_status", new String [ ] {
                    Integer.toString( _page.getNodeStatus( ) )
            } );
            parameters.put( Parameters.PAGE_NAME, new String [ ] {
                    _page.getName( )
            } );
            parameters.put( Parameters.PARENT_ID, new String [ ] {
                    Integer.toString( _page.getParentPageId( ) )
            } );
            parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                    _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
            } );
            MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters );
            assertThrows( AccessDeniedException.class, ( ) -> _bean.doModifyPage( multipartRequest ) );
            assertEquals( _randomPageName, PageHome.findByPrimaryKey( _page.getId( ) ).getDescription( ) );
        }
        finally
        {
            removeUser( user );
        }
    }

    /**
     * A page outside the perimeter of the user (no permission VIEW) is not shown by the site administration, and its name is not given by
     * the confirmation of its removal (no permission MANAGE)
     */
    @Test
    public void testPageOutsideThePerimeterNotShown( ) throws AccessDeniedException
    {
        AdminUser user = getUserWithPermissions( Page.RESOURCE_TYPE );
        PageHome.updateAuthorizationNode( _page.getId( ), _page.getId( ) );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            loginUser( request, user );
            request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
            String strHtml = _bean.getAdminPage( request );
            assertFalse( strHtml.contains( _randomPageName ), "page outside the perimeter not shown" );

            MockHttpServletRequest remove = new MockHttpServletRequest( );
            loginUser( remove, user );
            remove.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
            _bean.getRemovePage( remove );
            AdminMessage message = AdminMessageService.getMessage( remove );
            assertNotNull( message );
            assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
            assertFalse( message.getText( Locale.FRANCE ).contains( _randomPageName ), "name not given" );
        }
        finally
        {
            removeUser( user );
        }
    }

    @Test
    public void testDoRemovePageWithoutPermission( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUser user = getUserWithPermissions( Page.RESOURCE_TYPE, PageResourceIdService.PERMISSION_VIEW );
        PageHome.updateAuthorizationNode( _page.getId( ), _page.getId( ) );
        try
        {
            loginUser( request, user );
            request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
            request.addParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "jsp/admin/site/DoRemovePage.jsp" ) );
            assertThrows( AccessDeniedException.class, ( ) -> _bean.doRemovePage( request ) );
            assertTrue( PageHome.checkPageExist( _page.getId( ) ) );
        }
        finally
        {
            removeUser( user );
        }
    }

    @Test
    public void testDoModifyPagePageDataError( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        // empty page name parameter
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                ""
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );
        _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        Page page = PageHome.findByPrimaryKey( _page.getId( ) );
        assertEquals( _randomPageName, page.getName( ) );
    }
    @Test
    public void testDoModifyPageInexistentParentPage( ) throws AccessDeniedException, IOException
    {
        int origParentPageId = _page.getParentPageId( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                "567894535"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );
        _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        Page page = PageHome.findByPrimaryKey( _page.getId( ) );
        assertEquals( origParentPageId, page.getParentPageId( ) );
    }
    @Test
    public void testDoModifyPagePictureError( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( "update_image", new String [ ] {
                "update_image"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );
        Map<String, List<MultipartItem>> fileItems = new HashMap<>( );
        List<MultipartItem> items = new ArrayList<>( );
        MockMultipartItem fileItem = TemporaryMultipartItemFactory.create( "image_content", "", "" );
        items.add( fileItem );
        fileItems.put( "image_content", items );
        _bean.doModifyPage( new MultipartHttpServletRequest( request, fileItems, parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        Page page = PageHome.findByPrimaryKey( _page.getId( ) );
        assertNull( page.getImageContent( ) );
        assertNull( page.getMimeType( ) );
    }
    @Test
    public void testDoModifyPageInvalidToken( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        String descriptionMod = _page.getDescription( ) + "_mod";
        assertEquals( _randomPageName, _page.getDescription( ) );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                descriptionMod
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" ) + "b"
        } );
        try
        {
            _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Page page = PageHome.findByPrimaryKey( _page.getId( ) );
            assertEquals( _randomPageName, page.getDescription( ) );
        }
    }
    @Test
    public void testDoModifyPageNoToken( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        String descriptionMod = _page.getDescription( ) + "_mod";
        assertEquals( _randomPageName, _page.getDescription( ) );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                descriptionMod
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        try
        {
            _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            Page page = PageHome.findByPrimaryKey( _page.getId( ) );
            assertEquals( _randomPageName, page.getDescription( ) );
        }
    }
    @Test
    public void testDoModifyPageUpdateDateError( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( )
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );
        parameters.put( Parameters.PARAMETER_DISPLAY_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getDisplayDateUpdate( ) )
        } );
        parameters.put( Parameters.PARAMETER_ENABLE_MANUAL_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getIsManualDateUpdate( ) )
        } );
        // Missing Update Date value
        parameters.put( Parameters.PARAMETER_MANUAL_UPDATE_DATE, new String [ ] {
                ""
        } );
        _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }
    @Test
    public void testGetAdminPageBlockChildPage( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, _adminUser, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        request.addParameter( "param_block", "5" );
        String html = _bean.getAdminPage( request );
        assertNotNull( html );
    }
    @Test
    public void testGetAdminPageBlockPortlets( ) throws PasswordResetException, AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, _adminUser, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        _bean.init( request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );
        request.addParameter( "param_block", "6" );
        String html = _bean.getAdminPage( request );
        assertNotNull( html );
    }

    @Test
    public void testDoCreateChildPage( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( ) + "_child"
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( Parameters.PARAMETER_DISPLAY_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getDisplayDateUpdate( ) )
        } );
        parameters.put( Parameters.PARAMETER_ENABLE_MANUAL_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getIsManualDateUpdate( ) )
        } );
        parameters.put( Parameters.PARAMETER_MANUAL_UPDATE_DATE, new String [ ] {
                "01/01/2017"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_childpage.html" )
        } );

        Collection<Page> children = PageHome.getChildPages( _page.getId( ) );
        assertNotNull( children );
        assertTrue( children.isEmpty( ) );
        Map<String, List<MultipartItem>> fileItems = new HashMap<>( );
        List<MultipartItem> listItems = new ArrayList<>( );
        MockMultipartItem pageImageFile = TemporaryMultipartItemFactory.create( "image_content", "", "" );
        pageImageFile.getOutputStream( ).write( new byte [ 1] );
        listItems.add( pageImageFile );
        fileItems.put( "image_content", listItems );
        _bean.doCreateChildPage( new MultipartHttpServletRequest( request, fileItems, parameters ) );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNull( message );
        children = PageHome.getChildPages( _page.getId( ) );
        assertNotNull( children );
        assertFalse( children.isEmpty( ) );
        assertTrue( children.stream( ).allMatch( page -> page.getParentPageId( ) == _page.getId( ) && page.getName( ).equals( _page.getName( ) + "_child" ) ) );
    }
    @Test
    public void testDoCreateChildPageWithoutImage( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                ""
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                ""
        } );
        parameters.put( "node_status", new String [ ] {
                "0"
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( ) + "_child"
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( Parameters.PARAMETER_DISPLAY_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getDisplayDateUpdate( ) )
        } );
        parameters.put( Parameters.PARAMETER_ENABLE_MANUAL_UPDATE_DATE, new String [ ] {
                Boolean.toString( _page.getIsManualDateUpdate( ) )
        } );
        parameters.put( Parameters.PARAMETER_MANUAL_UPDATE_DATE, new String [ ] {
                "01/01/2017"
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_childpage.html" )
        } );

        _bean.doCreateChildPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );

        Collection<Page> children = PageHome.getChildPages( _page.getId( ) );
        assertEquals( 1, children.size( ) );
        Page child = PageHome.findByPrimaryKey( children.iterator( ).next( ).getId( ) );
        assertEquals( Integer.valueOf( child.getId( ) ), child.getIdAuthorizationNode( ) );
    }

    @Test
    public void testDoCreateChildPageInvalidToken( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( ) + "_child"
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_childpage.html" ) + "b"
        } );
        Collection<Page> children = PageHome.getChildPages( _page.getId( ) );
        assertNotNull( children );
        assertTrue( children.isEmpty( ) );
        Map<String, List<MultipartItem>> fileItems = new HashMap<>( );
        List<MultipartItem> listItems = new ArrayList<>( );
        MockMultipartItem pageImageFile = TemporaryMultipartItemFactory.create( "image_content", "", "" );
        pageImageFile.getOutputStream( ).write( new byte [ 1] );
        listItems.add( pageImageFile );
        fileItems.put( "image_content", listItems );
        try
        {
            _bean.doCreateChildPage( new MultipartHttpServletRequest( request, fileItems, parameters ) );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            children = PageHome.getChildPages( _page.getId( ) );
            assertNotNull( children );
            assertTrue( children.isEmpty( ) );
        }
    }
    @Test
    public void testDoCreateChildPageNoToken( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginUser( request, _adminUser );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                _page.getName( ) + "_child"
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        Collection<Page> children = PageHome.getChildPages( _page.getId( ) );
        assertNotNull( children );
        assertTrue( children.isEmpty( ) );
        Map<String, List<MultipartItem>> fileItems = new HashMap<>( );
        List<MultipartItem> listItems = new ArrayList<>( );
        MockMultipartItem pageImageFile = TemporaryMultipartItemFactory.create( "image_content", "", "" );
        pageImageFile.getOutputStream( ).write( new byte [ 1] );
        listItems.add( pageImageFile );
        fileItems.put( "image_content", listItems );
        try
        {
            _bean.doCreateChildPage( new MultipartHttpServletRequest( request, fileItems, parameters ) );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            children = PageHome.getChildPages( _page.getId( ) );
            assertNotNull( children );
            assertTrue( children.isEmpty( ) );
        }
    }

    /**
     * The page of the site administration, for a user with the right to administer the site and the roles given
     */
    private String getAdminPageHtml( AdminUser user ) throws AccessDeniedException
    {
        Map<String, Right> rights = new HashMap<>( );
        rights.put( AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE, RightHome.findByPrimaryKey( AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE ) );
        user.setRights( rights );
        user.setLocale( Locale.FRENCH );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( Parameters.PAGE_ID, Integer.toString( _page.getId( ) ) );
        request.addParameter( "param_block", "2" );
        AdminUserUtils.registerAdminUser( request, user );
        _bean.init( request, AdminPageJspBean.RIGHT_MANAGE_ADMIN_SITE );

        return _bean.getAdminPage( request );
    }

    /**
     * A user holding a new role, with the permissions given on the resource type given, on every resource
     */
    private AdminUser getUserWithPermissions( String strResourceType, String... strPermissions )
    {
        String strRoleKey = "ROLE_" + new BigInteger( 40, new SecureRandom( ) ).toString( 32 );

        for ( String strPermission : strPermissions )
        {
            RBAC rbac = new RBAC( );
            rbac.setResourceTypeKey( strResourceType );
            rbac.setPermissionKey( strPermission );
            rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
            rbac.setRoleKey( strRoleKey );
            RBACHome.create( rbac );
        }

        RBACRole role = new RBACRole( );
        role.setKey( strRoleKey );
        role.setDescription( strRoleKey );
        AdminUser user = new AdminUser( );
        Map<String, RBACRole> roles = new HashMap<>( );
        roles.put( strRoleKey, role );
        user.setRoles( roles );

        return user;
    }

    /**
     * Adds a permission on all the resources of a type to the role of a test user
     */
    private static void addPermission( AdminUser user, String strResourceType, String strPermission )
    {
        RBAC rbac = new RBAC( );
        rbac.setResourceTypeKey( strResourceType );
        rbac.setPermissionKey( strPermission );
        rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        rbac.setRoleKey( user.getRoles( ).keySet( ).iterator( ).next( ) );
        RBACHome.create( rbac );
    }

    @Test
    public void testGetAdminPageManageTabs( ) throws AccessDeniedException
    {
        // The test page sits under the authorization node of the root page, as the pages of a site do: without a node, everyone may manage it
        _page.setIdAuthorizationNode( PageHome.findByPrimaryKey( PortalService.getRootPageId( ) ).getIdAuthorizationNode( ) );
        PageHome.update( _page );
        assertNotNull( PageHome.findByPrimaryKey( _page.getId( ) ).getIdAuthorizationNode( ) );

        // The user who may manage the page, and no portlet: the properties and the child page tabs and the button adding a child page,
        // not the portlets nor the add tabs
        String strHtml = getAdminPageHtml( _adminUser );
        assertTrue( strHtml.contains( "id=\"lutece-site-tab-properties\"" ) );
        assertTrue( strHtml.contains( "id=\"lutece-site-tab-childpage\"" ) );
        assertTrue( strHtml.contains( "data-lutece-site-open-tab=\"childpage\"" ) );
        assertFalse( strHtml.contains( "id=\"lutece-site-tab-portlets\"" ) );
        assertFalse( strHtml.contains( "id=\"lutece-site-tab-add\"" ) );

        // The user who may manage and create portlets, and not the page: the portlets and the add tabs only, even when the URL asks for
        // the properties
        AdminUser portletUser = getUserWithPermissions( PortletType.RESOURCE_TYPE, PortletResourceIdService.PERMISSION_MANAGE,
                PortletResourceIdService.PERMISSION_CREATE );
        // seeing the page requires the permission VIEW on it
        addPermission( portletUser, Page.RESOURCE_TYPE, PageResourceIdService.PERMISSION_VIEW );

        try
        {
            strHtml = getAdminPageHtml( portletUser );
            assertTrue( strHtml.contains( "id=\"lutece-site-tab-portlets\"" ) );
            assertTrue( strHtml.contains( "id=\"lutece-site-tab-add\"" ) );
            assertFalse( strHtml.contains( "id=\"lutece-site-tab-properties\"" ) );
            assertFalse( strHtml.contains( "id=\"lutece-site-panel-properties\"" ) );
            assertFalse( strHtml.contains( "id=\"lutece-site-tab-childpage\"" ) );
            assertFalse( strHtml.contains( "id=\"lutece-site-panel-childpage\"" ) );
            assertFalse( strHtml.contains( "data-lutece-site-open-tab=\"childpage\"" ) );
        }
        finally
        {
            removeUser( portletUser );
        }

        // A user without any of these rights: no sidebar at all
        strHtml = getAdminPageHtml( new AdminUser( ) );
        assertFalse( strHtml.contains( "<aside class=\"lutece-site-inspector\"" ) );
        assertFalse( strHtml.contains( "id=\"lutece-site-tab-" ) );
    }

    /**
     * The error message of the modification of a page leads back to the properties of that page when there is no page to go back to
     */
    @Test
    public void testDoModifyPagePageDataErrorReturnsToThePageProperties( ) throws AccessDeniedException, IOException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        Map<String, String [ ]> parameters = new HashMap<>( );
        parameters.put( Parameters.PAGE_ID, new String [ ] {
                Integer.toString( _page.getId( ) )
        } );
        parameters.put( Parameters.PAGE_DESCRIPTION, new String [ ] {
                _page.getDescription( )
        } );
        parameters.put( Parameters.PAGE_TEMPLATE_ID, new String [ ] {
                Integer.toString( _page.getPageTemplateId( ) )
        } );
        parameters.put( Parameters.META_KEYWORDS, new String [ ] {
                _page.getMetaKeywords( )
        } );
        parameters.put( Parameters.META_DESCRIPTION, new String [ ] {
                _page.getMetaDescription( )
        } );
        parameters.put( "node_status", new String [ ] {
                Integer.toString( _page.getNodeStatus( ) )
        } );
        parameters.put( Parameters.PAGE_NAME, new String [ ] {
                ""
        } );
        parameters.put( Parameters.PARENT_ID, new String [ ] {
                Integer.toString( _page.getParentPageId( ) )
        } );
        parameters.put( SecurityTokenService.PARAMETER_TOKEN, new String [ ] {
                _securityTokenService.getToken( request, "admin/site/admin_page_block_property.html" )
        } );

        _bean.doModifyPage( new MultipartHttpServletRequest( request, Collections.emptyMap( ), parameters ) );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/site/AdminSite.jsp?page_id=" + _page.getId( ) + "&param_block=2" ), message.getBackUrl( ) );
    }

    /**
     * The order list of the properties form holds the current order of a page above the maximum of the property
     */
    @Test
    public void testOrdersListHoldsTheCurrentOrder( )
    {
        int nMax = _bean.getOrdersList( 1 ).size( );

        assertEquals( nMax, _bean.getOrdersList( nMax ).size( ) );
        assertEquals( nMax + 5, _bean.getOrdersList( nMax + 5 ).size( ) );
        assertEquals( String.valueOf( nMax + 5 ), _bean.getOrdersList( nMax + 5 ).get( nMax + 4 ).getCode( ) );
    }
}
