/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.web.resource;

import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.resource.IExtendableResource;
import fr.paris.lutece.portal.web.pluginaction.DefaultPluginActionResult;
import fr.paris.lutece.portal.web.pluginaction.IPluginActionResult;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.test.AdminUserUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The action of a plugin on an extendable resource gets the user of the session (the JSP does not call init)
 */
public class ExtendableResourceJspBeanTest extends LuteceTestCase
{
    private static final String PARAMETER_ACTION = "junit_extendable_action";

    /** Test action, invoked by its parameter, remembering the user it got */
    @ApplicationScoped
    public static class JunitAction implements IExtendableResourcePluginAction
    {
        static AdminUser _lastUser;

        @Override
        public boolean isInvoked( HttpServletRequest request )
        {
            return request.getParameter( PARAMETER_ACTION ) != null;
        }

        @Override
        public IPluginActionResult process( HttpServletRequest request, HttpServletResponse response, AdminUser adminUser, IExtendableResource sessionFields )
        {
            _lastUser = adminUser;
            return new DefaultPluginActionResult( );
        }

        @Override
        public void fillModel( HttpServletRequest request, AdminUser adminUser, Map<String, Object> model )
        {
        }

        @Override
        public String getButtonTemplate( )
        {
            return null;
        }

        @Override
        public String getName( )
        {
            return "junit";
        }
    }

    @Test
    public void testActionGetsTheUserOfTheSession( ) throws AccessDeniedException
    {
        AdminUser user = new AdminUser( );
        user.setAccessCode( "junit_ext" );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        AdminUserUtils.registerAdminUserWithRight( request, user, "CORE_ADMIN_SITE" );
        request.addParameter( PARAMETER_ACTION, "1" );
        JunitAction._lastUser = null;

        new ExtendableResourceJspBean( ).doProcessExtendableResourceAction( request, new MockHttpServletResponse( ) );

        assertNotNull( JunitAction._lastUser, "the action gets a user" );
        assertEquals( "junit_ext", JunitAction._lastUser.getAccessCode( ) );
    }

    @Test
    public void testActionRefusedWithoutUser( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( PARAMETER_ACTION, "1" );
        assertThrows( AccessDeniedException.class,
                ( ) -> new ExtendableResourceJspBean( ).doProcessExtendableResourceAction( request, new MockHttpServletResponse( ) ) );
    }
}
