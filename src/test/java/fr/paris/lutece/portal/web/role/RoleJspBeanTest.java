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
package fr.paris.lutece.portal.web.role;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.role.Role;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.role.RoleHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;
import jakarta.inject.Inject;

public class RoleJspBeanTest extends LuteceTestCase
{
    private static final String PARAMETER_PAGE_ROLE = "role";
    private @Inject RoleJspBean bean;
    private Role role;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        role = new Role( );
        role.setRole( getRandomName( ) );
        role.setRoleDescription( role.getRole( ) );
        role.setWorkgroup( AdminWorkgroupService.ALL_GROUPS );
        RoleHome.create( role );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        RoleHome.remove( role.getRole( ) );
    }

    private void login( MockHttpServletRequest request, AdminUser user ) throws AccessDeniedException
    {
        AdminUserUtils.registerAdminUserWithRight( request, user, RoleJspBean.RIGHT_ROLES_MANAGEMENT );
        bean.init( request, RoleJspBean.RIGHT_ROLES_MANAGEMENT );
    }

    @Test
    public void testDoModifyPageRoleOtherWorkgroup( ) throws AccessDeniedException
    {
        Role other = new Role( );
        other.setRole( getRandomName( ) );
        other.setRoleDescription( other.getRole( ) );
        other.setWorkgroup( getRandomName( ) );
        RoleHome.create( other );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            login( request, new AdminUser( ) );
            request.setParameter( "role", other.getRole( ) );
            request.setParameter( "role_description", other.getRoleDescription( ) + "_mod" );
            request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );
            request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                    _securityTokenService.getToken( request, "admin/role/modify_page_role.html" ) );

            assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyPageRole( request ) );
            Role stored = RoleHome.findByPrimaryKey( other.getRole( ) );
            assertEquals( other.getRoleDescription( ), stored.getRoleDescription( ) );
            assertEquals( other.getWorkgroup( ), stored.getWorkgroup( ) );
        }
        finally
        {
            RoleHome.remove( other.getRole( ) );
        }
    }

    @Test
    public void testDoModifyPageRoleToOtherWorkgroup( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( "role_description", role.getRoleDescription( ) );
        request.setParameter( "workgroup_key", getRandomName( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/role/modify_page_role.html" ) );

        assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyPageRole( request ) );
        assertEquals( AdminWorkgroupService.ALL_GROUPS, RoleHome.findByPrimaryKey( role.getRole( ) ).getWorkgroup( ) );
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }
    @Test
    public void testGetRemovePageRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        // no args
        bean.getRemovePageRole( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        ReferenceList listLanguages = I18nService.getAdminLocales( Locale.FRANCE );
        for ( ReferenceItem lang : listLanguages )
        {
            assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( PARAMETER_PAGE_ROLE ) );
        }
        // invalid arg
        request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.addParameter( PARAMETER_PAGE_ROLE, role.getRole( ) );
        bean.getRemovePageRole( request );
        message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        for ( ReferenceItem lang : listLanguages )
        {
            assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( role.getRole( ) ) );
        }
        // valid arg
        request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.addParameter( PARAMETER_PAGE_ROLE, role.getRole( ) );
        bean.getRemovePageRole( request );
        message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        for ( ReferenceItem lang : listLanguages )
        {
            assertTrue( message.getText( new Locale( lang.getCode( ) ) ).contains( role.getRole( ) ) );
        }
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
    }
    @Test
    public void testDoCreatePageRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        final String name = getRandomName( );
        request.setParameter( "role", name );
        request.setParameter( "role_description", name );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/role/create_page_role.html" ) );

        assertNull( RoleHome.findByPrimaryKey( name ) );
        try
        {
            bean.doCreatePageRole( request );
            Role stored = RoleHome.findByPrimaryKey( name );
            assertNotNull( stored );
            assertEquals( name, stored.getRole( ) );
            assertEquals( name, stored.getRoleDescription( ) );
            assertEquals( AdminWorkgroupService.ALL_GROUPS, stored.getWorkgroup( ) );
        }
        finally
        {
            RoleHome.remove( name );
        }
    }
    @Test
    public void testDoCreatePageRoleInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        final String name = getRandomName( );
        request.setParameter( "role", name );
        request.setParameter( "role_description", name );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/role/create_page_role.html" ) + "b" );

        assertNull( RoleHome.findByPrimaryKey( name ) );
        try
        {
            bean.doCreatePageRole( request );
            fail( "Shoud have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( RoleHome.findByPrimaryKey( name ) );
        }
        finally
        {
            RoleHome.remove( name );
        }
    }
    @Test
    public void testDoCreatePageRoleNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        final String name = getRandomName( );
        request.setParameter( "role", name );
        request.setParameter( "role_description", name );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );

        assertNull( RoleHome.findByPrimaryKey( name ) );
        try
        {
            bean.doCreatePageRole( request );
            fail( "Shoud have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNull( RoleHome.findByPrimaryKey( name ) );
        }
        finally
        {
            RoleHome.remove( name );
        }
    }
    @Test
    public void testDoModifyPageRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( "role_description", role.getRoleDescription( ) + "_mod" );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/role/modify_page_role.html" ) );

        assertEquals( role.getRoleDescription( ), RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
        bean.doModifyPageRole( request );
        assertEquals( role.getRoleDescription( ) + "_mod", RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
    }
    @Test
    public void testDoModifyPageRoleInvalidtoken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( "role_description", role.getRoleDescription( ) + "_mod" );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/role/modify_page_role.html" ) + "b" );

        assertEquals( role.getRoleDescription( ), RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
        try
        {
            bean.doModifyPageRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( role.getRoleDescription( ), RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
        }
    }
    @Test
    public void testDoModifyPageRoleNotoken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( "role_description", role.getRoleDescription( ) + "_mod" );
        request.setParameter( "workgroup_key", AdminWorkgroupService.ALL_GROUPS );

        assertEquals( role.getRoleDescription( ), RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
        try
        {
            bean.doModifyPageRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( role.getRoleDescription( ), RoleHome.findByPrimaryKey( role.getRole( ) ).getRoleDescription( ) );
        }
    }
    @Test
    public void testDoRemovePageRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "DoRemovePageRole.jsp" ) );

        assertNotNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
        bean.doRemovePageRole( request );
        assertNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
    }
    @Test
    public void testDoRemovePageRoleInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "DoRemovePageRole.jsp" ) + "b" );

        assertNotNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
        try
        {
            bean.doRemovePageRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
        }
    }
    @Test
    public void testDoRemovePageRoleNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, new AdminUser( ) );
        request.setParameter( "role", role.getRole( ) );

        assertNotNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
        try
        {
            bean.doRemovePageRole( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertNotNull( RoleHome.findByPrimaryKey( role.getRole( ) ) );
        }
    }

    /**
     * The error message of the creation of a role leads back to the creation form when there is no page to go back to
     */
    @Test
    public void testDoCreatePageRoleMissingFieldReturnsToTheCreationScreen( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.doCreatePageRole( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/role/CreatePageRole.jsp" ), message.getBackUrl( ) );
    }

    /**
     * The modification form of a role opened without a role, or with a role that does not exist, shows the roles list
     */
    @Test
    public void testGetModifyPageRoleWithoutOrUnknownRole( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), RoleJspBean.RIGHT_ROLES_MANAGEMENT );
        bean.init( request, RoleJspBean.RIGHT_ROLES_MANAGEMENT );
        String strManagePage = bean.getManagePageRole( request );

        assertEquals( strManagePage, bean.getModifyPageRole( request ) );

        request.addParameter( PARAMETER_PAGE_ROLE, "unknown_" + getRandomName( ) );
        assertEquals( strManagePage, bean.getModifyPageRole( request ) );
    }
}
