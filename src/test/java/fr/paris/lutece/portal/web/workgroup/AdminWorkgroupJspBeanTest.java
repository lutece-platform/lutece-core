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
package fr.paris.lutece.portal.web.workgroup;

import java.util.List;
import org.apache.logging.log4j.Level;
import fr.paris.lutece.portal.service.init.LogCapture;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroup;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;
import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.util.password.IPasswordFactory;

public class AdminWorkgroupJspBeanTest extends LuteceTestCase
{
    private @Inject IPasswordFactory _passwordFactory;
    private AdminUser _administrator;
    private AdminWorkgroup adminWorkgroup;
    private @Inject AdminWorkgroupJspBean bean;
    private @Inject ISecurityTokenService _securityTokenService;

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        // an administrator of the test, so that the "admin" account of the initial data is never used
        _administrator = AdminUserTestUtils.createAdministrator( _passwordFactory );
        adminWorkgroup = new AdminWorkgroup( );
        adminWorkgroup.setKey( getRandomName( ) );
        adminWorkgroup.setDescription( adminWorkgroup.getKey( ) );
        AdminWorkgroupHome.create( adminWorkgroup );
    }

    private void loginAdmin( MockHttpServletRequest request ) throws AccessDeniedException
    {
        login( request, new AdminUser( ) );
    }

    private void login( MockHttpServletRequest request, AdminUser user ) throws AccessDeniedException
    {
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_WORKGROUPS_MANAGEMENT" );
        bean.init( request, "CORE_WORKGROUPS_MANAGEMENT" );
    }

    private AdminUser getLevel1User( String... workgroupKeys )
    {
        AdminUser user = new AdminUser( );
        user.setUserLevel( 1 );
        user.setUserWorkgroups( new ArrayList<>( Arrays.asList( workgroupKeys ) ) );
        return user;
    }

    @Test
    public void testDoModifyWorkgroupNotMember( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, getLevel1User( ) );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "workgroup_description", adminWorkgroup.getDescription( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/modify_workgroup.html" ) );

        assertThrows( AccessDeniedException.class, ( ) -> bean.doModifyWorkgroup( request ) );
        assertEquals( adminWorkgroup.getDescription( ), AdminWorkgroupHome.findByPrimaryKey( adminWorkgroup.getKey( ) ).getDescription( ) );
    }

    @Test
    public void testDoModifyWorkgroupMember( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, getLevel1User( adminWorkgroup.getKey( ) ) );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "workgroup_description", adminWorkgroup.getDescription( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/modify_workgroup.html" ) );

        bean.doModifyWorkgroup( request );
        assertEquals( adminWorkgroup.getDescription( ) + "_mod", AdminWorkgroupHome.findByPrimaryKey( adminWorkgroup.getKey( ) ).getDescription( ) );
    }

    /**
     * The previous / next links of the assignment screen go only through the workgroups of the user: the keys of the others are not given
     */
    @Test
    public void testAssignUsersNavigatorOnlyThroughOwnWorkgroups( ) throws AccessDeniedException
    {
        AdminWorkgroup other = new AdminWorkgroup( );
        // just after the workgroup of the user in the order of the keys: the next link would give it
        other.setKey( adminWorkgroup.getKey( ) + "0" );
        other.setDescription( other.getKey( ) );
        AdminWorkgroupHome.create( other );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            login( request, getLevel1User( adminWorkgroup.getKey( ) ) );
            // the list of the workgroups resets the navigator of the session
            bean.getManageWorkgroups( request );
            request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
            String strHtml = bean.getAssignUsers( request );
            assertFalse( strHtml.contains( other.getKey( ) ), "key of a workgroup of which the user is not a member" );
        }
        finally
        {
            // the users of the workgroup first: a creation through the bean adds its creator
            AdminWorkgroupHome.removeAllUsersForWorkgroup( other.getKey( ) );
            AdminWorkgroupHome.remove( other.getKey( ) );
        }
    }

    @Test
    public void testDoAssignUsersNotMember( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, getLevel1User( ) );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = _administrator;
        request.setParameter( "list_users", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

        assertThrows( AccessDeniedException.class, ( ) -> bean.doAssignUsers( request ) );
        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
    }

    @Test
    public void testDoAssignUsersHigherLevelUser( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        login( request, getLevel1User( adminWorkgroup.getKey( ) ) );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = _administrator;
        request.setParameter( "list_users", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

        assertThrows( AccessDeniedException.class, ( ) -> bean.doAssignUsers( request ) );
        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        AdminWorkgroupHome.removeAllUsersForWorkgroup( adminWorkgroup.getKey( ) );
        AdminWorkgroupHome.remove( adminWorkgroup.getKey( ) );
        AdminUserTestUtils.removeUser( _administrator );
    }
    @Test
    public void testDoAssignUsers( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = _administrator;
        request.setParameter( "list_users", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        bean.doAssignUsers( request );
        assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
    }
    @Test
    public void testDoAssignUsersInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = _administrator;
        request.setParameter( "list_users", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) + "b" );

        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doAssignUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        }
    }
    @Test
    public void testDoAssignUsersNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = _administrator;
        request.setParameter( "list_users", Integer.toString( user.getUserId( ) ) );

        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doAssignUsers( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        }
    }
    @Test
    public void testGetAssignUsers( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        AdminUser user = new AdminUser( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_WORKGROUPS_MANAGEMENT" );
        bean.init( request, "CORE_WORKGROUPS_MANAGEMENT" );

        String html = bean.getAssignUsers( request );

        assertNotNull( html );
    }
    @Test
    public void testDoCreateWorkgroup( ) throws AccessDeniedException
    {
        final String key = getRandomName( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        AdminUser user = new AdminUser( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_WORKGROUPS_MANAGEMENT" );
        request.setParameter( "workgroup_key", key );
        request.setParameter( "workgroup_description", key );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/create_workgroup.html" ) );

        assertFalse( AdminWorkgroupHome.checkExistWorkgroup( key ) );
        bean.init( request, "CORE_WORKGROUPS_MANAGEMENT" );
        bean.doCreateWorkgroup( request );
        assertTrue( AdminWorkgroupHome.checkExistWorkgroup( key ) );

        // the users of the workgroup first: a creation through the bean adds its creator
        AdminWorkgroupHome.removeAllUsersForWorkgroup( key );
        AdminWorkgroupHome.remove( key );
    }
    @Test
    public void testDoCreateWorkgroupInvalidToken( ) throws AccessDeniedException
    {
        final String key = getRandomName( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        AdminUser user = new AdminUser( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_WORKGROUPS_MANAGEMENT" );
        request.setParameter( "workgroup_key", key );
        request.setParameter( "workgroup_description", key );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/create_workgroup.html" ) + "b" );

        assertFalse( AdminWorkgroupHome.checkExistWorkgroup( key ) );
        bean.init( request, "CORE_WORKGROUPS_MANAGEMENT" );
        try
        {
            bean.doCreateWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminWorkgroupHome.checkExistWorkgroup( key ) );
        }

        // the users of the workgroup first: a creation through the bean adds its creator
        AdminWorkgroupHome.removeAllUsersForWorkgroup( key );
        AdminWorkgroupHome.remove( key );
    }
    @Test
    public void testDoCreateWorkgroupNoToken( ) throws AccessDeniedException
    {
        final String key = getRandomName( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        AdminUser user = new AdminUser( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_WORKGROUPS_MANAGEMENT" );
        request.setParameter( "workgroup_key", key );
        request.setParameter( "workgroup_description", key );

        assertFalse( AdminWorkgroupHome.checkExistWorkgroup( key ) );
        bean.init( request, "CORE_WORKGROUPS_MANAGEMENT" );
        try
        {
            bean.doCreateWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertFalse( AdminWorkgroupHome.checkExistWorkgroup( key ) );
        }

        // the users of the workgroup first: a creation through the bean adds its creator
        AdminWorkgroupHome.removeAllUsersForWorkgroup( key );
        AdminWorkgroupHome.remove( key );
    }
    @Test
    public void testDoModifyWorkgroup( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "workgroup_description", adminWorkgroup.getDescription( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/modify_workgroup.html" ) );

        assertEquals( adminWorkgroup.getKey( ), adminWorkgroup.getDescription( ) );
        bean.doModifyWorkgroup( request );
        assertEquals( adminWorkgroup.getDescription( ) + "_mod", AdminWorkgroupHome.findByPrimaryKey( adminWorkgroup.getKey( ) ).getDescription( ) );
    }
    @Test
    public void testDoModifyWorkgroupInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "workgroup_description", adminWorkgroup.getDescription( ) + "_mod" );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/modify_workgroup.html" ) + "b" );

        assertEquals( adminWorkgroup.getKey( ), adminWorkgroup.getDescription( ) );
        try
        {
            bean.doModifyWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( adminWorkgroup.getDescription( ), AdminWorkgroupHome.findByPrimaryKey( adminWorkgroup.getKey( ) ).getDescription( ) );
        }
    }
    @Test
    public void testDoModifyWorkgroupNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "workgroup_description", adminWorkgroup.getDescription( ) + "_mod" );

        assertEquals( adminWorkgroup.getKey( ), adminWorkgroup.getDescription( ) );
        try
        {
            bean.doModifyWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertEquals( adminWorkgroup.getDescription( ), AdminWorkgroupHome.findByPrimaryKey( adminWorkgroup.getKey( ) ).getDescription( ) );
        }
    }
    @Test
    public void testGetConfirmRemoveWorkgroup( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );

        bean.getConfirmRemoveWorkgroup( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getRequestParameters( ).containsKey( SecurityTokenService.PARAMETER_TOKEN ) );
        assertTrue( message.getRequestParameters( ).containsKey( "workgroup_key" ) );
        assertEquals( adminWorkgroup.getKey( ), message.getRequestParameters( ).get( "workgroup_key" ) );
    }
    @Test
    public void testGetConfirmRemoveWorkgroupWithoutKey( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );

        bean.getConfirmRemoveWorkgroup( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }
    @Test
    public void testGetConfirmRemoveWorkgroupUnknownKey( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) + "_UNKNOWN" );

        bean.getConfirmRemoveWorkgroup( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_CONFIRMATION, message.getType( ) );
    }
    @Test
    public void testDoRemoveWorkgroup( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/workgroup/DoRemoveWorkgroup.jsp" ) );

        assertTrue( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
        bean.doRemoveWorkgroup( request );
        assertFalse( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
    }
    @Test
    public void testDoRemoveWorkgroupInvalidToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "jsp/admin/workgroup/DoRemoveWorkgroup.jsp" ) + "b" );

        assertTrue( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doRemoveWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
        }
    }
    @Test
    public void testDoRemoveWorkgroupNoToken( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );

        assertTrue( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doRemoveWorkgroup( request );
            fail( "Should have thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminWorkgroupHome.checkExistWorkgroup( adminWorkgroup.getKey( ) ) );
        }
    }
    @Test
    public void testDoUnAssignUser( ) throws AccessDeniedException
    {
        AdminUser user = _administrator;
        AdminWorkgroupHome.addUserForWorkgroup( user, adminWorkgroup.getKey( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

        assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        bean.doUnAssignUser( request );
        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
    }
    @Test
    public void testDoUnAssignUserInvalidToken( ) throws AccessDeniedException
    {
        AdminUser user = _administrator;
        AdminWorkgroupHome.addUserForWorkgroup( user, adminWorkgroup.getKey( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) + "b" );

        assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doUnAssignUser( request );
            fail( "Should have Thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        }
    }
    @Test
    public void testDoUnAssignUserNoToken( ) throws AccessDeniedException
    {
        AdminUser user = _administrator;
        AdminWorkgroupHome.addUserForWorkgroup( user, adminWorkgroup.getKey( ) );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "id_user", Integer.toString( user.getUserId( ) ) );

        assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        try
        {
            bean.doUnAssignUser( request );
            fail( "Should have Thrown" );
        }
        catch( AccessDeniedException e )
        {
            assertTrue( AdminWorkgroupHome.isUserInWorkgroup( user, adminWorkgroup.getKey( ) ) );
        }
    }

    private String getRandomName( )
    {
        Random rand = new SecureRandom( );
        BigInteger bigInt = new BigInteger( 128, rand );
        return "junit" + bigInt.toString( 36 );
    }

    /**
     * The error message of the creation of a workgroup leads back to the creation form when there is no page to go back to
     */
    @Test
    public void testDoCreateWorkgroupMissingFieldReturnsToTheCreationScreen( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        bean.doCreateWorkgroup( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertTrue( message.getBackUrl( ).endsWith( "jsp/admin/workgroup/CreateWorkgroup.jsp" ), message.getBackUrl( ) );
    }

    /**
     * The user added then withdrawn is written once each in the access log, nothing when the action is refused or changes nothing
     */
    @Test
    public void testAssignmentsAreWrittenInTheAccessLog( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        String strIdUser = Integer.toString( _administrator.getUserId( ) );
        request.setParameter( "workgroup_key", adminWorkgroup.getKey( ) );
        request.setParameter( "list_users", strIdUser );
        request.setParameter( "id_user", strIdUser );

        try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            assertThrows( AccessDeniedException.class, ( ) -> bean.doAssignUsers( request ) );
            assertThrows( AccessDeniedException.class, ( ) -> bean.doUnAssignUser( request ) );
            assertEquals( List.of( ), capture.messages( Level.INFO ) );

            for ( int i = 0; i < 4; i++ )
            {
                request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

                if ( i < 2 )
                {
                    bean.doAssignUsers( request );
                }
                else
                {
                    bean.doUnAssignUser( request );
                }
            }

            String strData = "{\"id_user\":" + strIdUser + ",\"workgroup\":\"" + adminWorkgroup.getKey( ) + "\"}";
            List<String> listMessages = capture.messages( Level.INFO );
            assertEquals( 2, listMessages.size( ) );
            assertTrue( listMessages.get( 0 ).contains( "|RIGHTS|lutece.admin.assignWorkgroup|" ) && listMessages.get( 0 ).contains( strData ), listMessages.get( 0 ) );
            assertTrue( listMessages.get( 1 ).contains( "|RIGHTS|lutece.admin.unassignWorkgroup|" ) && listMessages.get( 1 ).contains( strData ), listMessages.get( 1 ) );
        }
    }

    /**
     * Nothing is written for a workgroup that does not exist: a workgroup created later with this key would have members
     */
    @Test
    public void testDoAssignUsersUnknownWorkgroup( ) throws AccessDeniedException
    {
        String strUnknown = adminWorkgroup.getKey( ) + "x";
        MockHttpServletRequest request = new MockHttpServletRequest( );
        loginAdmin( request );
        request.setParameter( "workgroup_key", strUnknown );
        request.setParameter( "list_users", Integer.toString( _administrator.getUserId( ) ) );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN,
                _securityTokenService.getToken( request, "admin/workgroup/assign_users_workgroup.html" ) );

        bean.doAssignUsers( request );
        assertFalse( AdminWorkgroupHome.isUserInWorkgroup( _administrator, strUnknown ) );
    }
}
