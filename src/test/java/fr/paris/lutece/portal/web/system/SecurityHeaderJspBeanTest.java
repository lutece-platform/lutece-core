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
package fr.paris.lutece.portal.web.system;

import fr.paris.lutece.portal.business.securityheader.SecurityHeaderHome;
import fr.paris.lutece.portal.business.securityheader.SecurityHeader;
import java.util.List;
import org.apache.logging.log4j.Level;
import fr.paris.lutece.portal.service.init.LogCapture;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.inject.Inject;

/**
 * Tests of {@link SecurityHeaderJspBean}
 */
public class SecurityHeaderJspBeanTest extends LuteceTestCase
{
    @Inject
    private SecurityHeaderJspBean _bean;

    /**
     * A header without name gets the message of the validation instead of failing
     */
    @Test
    public void testCreateWithoutNameShowsTheError( ) throws Exception
    {
        AdminUser user = new AdminUser( );
        user.setLocale( Locale.FRENCH );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_SECURITY_HEADER_MANAGEMENT" );
        _bean.processController( request, new MockHttpServletResponse( ) );
        request.setParameter( "name", "" );
        request.setParameter( "value", "max-age=1" );
        request.setParameter( "description", "junit" );
        request.setParameter( "type", "page" );

        _bean.doCreateSecurityHeader( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
    }

    /**
     * The screen of the security headers shows the section of the sources declared by the modules, empty when no module declares any
     */
    @Test
    public void testManageScreenShowsTheModuleSources( ) throws Exception
    {
        AdminUser user = new AdminUser( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_SECURITY_HEADER_MANAGEMENT" );
        _bean.init( request, "CORE_SECURITY_HEADER_MANAGEMENT" );

        String strHtml = _bean.getManageSecurityHeaders( request );

        int nSection = strHtml.indexOf( "csp-module-sources" );
        assertTrue( nSection >= 0, "section of the module sources" );
        String strSection = strHtml.substring( nSection, Math.min( strHtml.length( ), nSection + 1500 ) );
        assertTrue( strSection.contains( "Sources declared by the modules" ) || strSection.contains( "Sources d\u00e9clar\u00e9es par les modules" ), strSection );
        // No module declares sources in the tests: the empty state, no table
        assertTrue( strSection.contains( "No module declares" ) || strSection.contains( "Aucun module ne d\u00e9clare" ), strSection );
        assertFalse( strSection.contains( "csp-module-sources-table" ), strSection );
    }

    /**
     * A header enabled, disabled and removed is written in the access log with its id and its name, never its value; nothing when it is already enabled
     */
    @Test
    public void testActionsAreWrittenInTheAccessLog( ) throws Exception
    {
        SecurityHeader securityHeader = new SecurityHeader( );
        securityHeader.setName( "X-Junit" );
        securityHeader.setValue( "junit-value" );
        securityHeader.setDescription( "junit" );
        securityHeader.setType( "page" );
        securityHeader.setPageCategory( "all" );
        SecurityHeaderHome.create( securityHeader );
        int nId = securityHeader.getId( );
        SecurityHeaderHome.updateIsActive( nId, false );

        try ( LogCapture capture = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            AdminUserUtils.registerAdminUserWithRight( request, new AdminUser( ), "CORE_SECURITY_HEADER_MANAGEMENT" );
            _bean.processController( request, new MockHttpServletResponse( ) );
            request.setParameter( "id_securityheader", Integer.toString( nId ) );
            _bean.doEnableSecurityHeaderAction( request );
            _bean.doEnableSecurityHeaderAction( request );
            _bean.doDisableSecurityHeaderAction( request );
            _bean.doRemoveSecurityHeader( request );
            _bean.doRefuseContentSecurityPolicySources( request );

            List<String> listMessages = capture.messages( Level.INFO );
            assertEquals( 3, listMessages.size( ), listMessages.toString( ) );
            assertTrue( listMessages.get( 0 ).contains( "|MODIFY|lutece.admin.enableSecurityHeader|" ) );
            assertTrue( listMessages.get( 1 ).contains( "|MODIFY|lutece.admin.disableSecurityHeader|" ) );
            assertTrue( listMessages.get( 2 ).contains( "|DELETE|lutece.admin.removeSecurityHeader|" ) );
            String strData = "{\"id_security_header\":" + nId + ",\"name\":\"X-Junit\"}";
            assertTrue( listMessages.stream( ).allMatch( s -> s.contains( strData ) && !s.contains( "junit-value" ) ) );
        }
        finally
        {
            SecurityHeaderHome.remove( nId );
        }
    }
}
