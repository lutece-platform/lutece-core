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
package fr.paris.lutece.portal.web.insert;

import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * InsertServiceSelectorJspBean Test Class
 */
public class InsertServiceSelectorJspBeanTest extends LuteceTestCase
{
    /**
     * Test of getServicesListPage method, of class fr.paris.lutece.portal.web.insertservice.InsertServiceSelectorJspBean.
     */
	@Test
    public void testGetServicesListPage( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "input", "text" );
        request.addParameter( "selected_text", "selected_text" );

        InsertServiceSelectorJspBean instance = new InsertServiceSelectorJspBean( );

        assertTrue( StringUtils.isNotEmpty( instance.getServicesListPage( request ) ) );
    }

    /**
     * Test of displayService method, of class fr.paris.lutece.portal.web.insertservice.InsertServiceSelectorJspBean.
     */
	@Test
    public void testDisplayService( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        InsertServiceSelectorJspBean instance = new InsertServiceSelectorJspBean( );

        assertTrue( StringUtils.isNotEmpty( instance.displayService( request ) ) );
    }

    /**
     * An insert service type that is unknown (or whose plugin is disabled) gives a stop message, not a NullPointerException.
     */
    @Test
    public void testDisplayServiceOfAnUnknownType( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "insert_service_type", "e2e_unknown_insert_service" );
        InsertServiceSelectorJspBean instance = new InsertServiceSelectorJspBean( );

        String strResult = instance.displayService( request );

        assertTrue( StringUtils.isNotEmpty( strResult ) );
        assertTrue( strResult.contains( "AdminMessage" ), strResult );
    }

    /**
     * A service the user may not use (permission USE) is not opened by its identifier: only the list was filtered
     */
    @Test
    public void testDisplayServiceRequiresThePermissionUse( ) throws Exception
    {
        fr.paris.lutece.portal.service.insert.InsertService service = new fr.paris.lutece.portal.service.insert.InsertService( ) {
            @Override
            public String getSelectorUI( jakarta.servlet.http.HttpServletRequest request )
            {
                return "junit-selector";
            }
        };
        service.setId( "junit_insert_use" );
        service.setPluginName( "core" );
        fr.paris.lutece.portal.service.insert.InsertServiceManager.registerInsertService( service );
        try
        {
            for ( int nLevel : new int [ ] { 3, 0 } )
            {
                fr.paris.lutece.portal.business.user.AdminUser user = new fr.paris.lutece.portal.business.user.AdminUser( );
                user.setUserLevel( nLevel );
                java.util.Map<String, fr.paris.lutece.portal.business.rbac.RBACRole> roles = new java.util.HashMap<>( );
                if ( nLevel == 0 )
                {
                    // the shipped role holding the permission on every insert service
                    roles.put( "super_admin", fr.paris.lutece.portal.business.rbac.RBACRoleHome.findByPrimaryKey( "super_admin" ) );
                }
                user.setRoles( roles );
                MockHttpServletRequest request = new MockHttpServletRequest( );
                fr.paris.lutece.test.AdminUserUtils.registerAdminUserWithRight( request, user, InsertServiceSelectorJspBean.RIGHT_MANAGE_LINK_SERVICE );
                request.addParameter( "insert_service_type", "junit_insert_use" );
                InsertServiceSelectorJspBean instance = new InsertServiceSelectorJspBean( );
                instance.init( request, InsertServiceSelectorJspBean.RIGHT_MANAGE_LINK_SERVICE );
                String strResult = instance.displayService( request );
                if ( nLevel == 0 )
                {
                    assertEquals( "junit-selector", strResult, "with the permission USE: opened" );
                }
                else
                {
                    assertTrue( strResult.contains( "AdminMessage" ), "without the permission USE: " + strResult );
                }
            }
        }
        finally
        {
            fr.paris.lutece.portal.service.insert.InsertServiceManager.unregisterInsertService( service );
        }
    }

    /**
     * The insert page renders when the request has no input parameter (an insert service that does not pass it): TinyMCE insert,
     * no InvalidReferenceException.
     */
    @Test
    public void testDoInsertIntoElementWithoutInput( )
    {
        for ( String strMode : new String [ ] {
                "1", "2"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "mode", strMode );
            request.addParameter( "insert", "<p>junit</p>" );

            String strHtml = new InsertServiceSelectorJspBean( ).doInsertIntoElement( request );

            assertTrue( strHtml.contains( "junit" ), "mode " + strMode + ": " + strHtml );
        }
    }

    /**
     * Without a mode parameter, the insert page is the default one (mode 1), not a NullPointerException.
     */
    @Test
    public void testDoInsertIntoElementWithoutMode( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "input", "tinymce" );
        request.getSession( true ).setAttribute( InsertServiceSelectorJspBean.SESSION_INSERT, "<p>junit</p>" );

        String strHtml = new InsertServiceSelectorJspBean( ).doInsertIntoElement( request );

        assertTrue( strHtml.contains( "switch ( isIt )" ), strHtml );
        assertTrue( strHtml.contains( "junit" ), strHtml );
    }
}
