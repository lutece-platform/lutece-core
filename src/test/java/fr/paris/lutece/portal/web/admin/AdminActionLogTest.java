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

import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.portal.service.security.AccessLoggerConstants;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Test of the actions of an administrator written in the access log
 */
public class AdminActionLogTest extends LuteceTestCase
{
    private static final String CODE = "junit.removeItems";

    /**
     * One line with what was asked for and what was done, which tells when the action stopped before its end
     */
    @Test
    public void testBulkAction( )
    {
        TestJspBean bean = new TestJspBean( );

        try ( LogCapture log = new LogCapture( "lutece.accessLogger.BO" ) )
        {
            bean.logAdminBulkAction( AccessLoggerConstants.EVENT_TYPE_DELETE, CODE, 3, 0, false, Map.of( "id_form", 7 ) );
            assertTrue( log.messages( Level.INFO ).isEmpty( ) );

            bean.logAdminBulkAction( AccessLoggerConstants.EVENT_TYPE_DELETE, CODE, 3, 2, false, Map.of( "id_form", 7 ) );
            bean.logAdminBulkAction( AccessLoggerConstants.EVENT_TYPE_DELETE, CODE, 3, 3, true, Map.of( "id_form", 7 ) );

            List<String> listLines = log.messages( Level.INFO );
            assertEquals( 2, listLines.size( ) );
            assertTrue( listLines.get( 0 ).contains( CODE ), listLines.get( 0 ) );
            assertTrue( listLines.get( 0 ).contains( "requested" ), listLines.get( 0 ) );
            assertTrue( listLines.get( 0 ).contains( "failed" ), listLines.get( 0 ) );
            assertFalse( listLines.get( 1 ).contains( "failed" ), listLines.get( 1 ) );
        }
    }

    /**
     * The error of the action is not hidden by one of the access log: called in a finally block
     */
    @Test
    public void testBulkActionNeverThrows( )
    {
        new TestJspBean( ).logAdminBulkAction( AccessLoggerConstants.EVENT_TYPE_DELETE, CODE, 3, 2, false, null );
    }

    private static class TestJspBean extends AdminFeaturesPageJspBean
    {
        private static final long serialVersionUID = 1L;

        @Override
        public AdminUser getUser( )
        {
            return new AdminUser( );
        }
    }
}
