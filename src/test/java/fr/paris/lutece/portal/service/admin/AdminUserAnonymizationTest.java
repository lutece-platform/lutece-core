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
package fr.paris.lutece.portal.service.admin;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.user.AdminUserTestUtils;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The fields of an anonymized administrator are replaced by random values, not by a digest of the former values
 */
public class AdminUserAnonymizationTest extends LuteceTestCase
{
    private static AdminUser createUser( String strFirstName )
    {
        AdminUser user = new AdminUser( );
        user.setAccessCode( "anon" + new SecureRandom( ).nextLong( ) );
        user.setFirstName( strFirstName );
        user.setLastName( "Durand" );
        user.setEmail( "jean.durand@example.test" );
        user.setStatus( AdminUser.ACTIVE_CODE );
        AdminUserHome.create( user );
        return user;
    }

    @Test
    public void testAnonymizedFieldsAreRandom( )
    {
        Map<String, Boolean> status = AdminUserHome.getAnonymizationStatusUserStaticField( );
        for ( String strField : new String [ ] { "access_code", "first_name", "last_name", "email" } )
        {
            AdminUserHome.updateAnonymizationStatusUserStaticField( strField, true );
        }
        AdminUser user1 = createUser( "Jean" );
        AdminUser user2 = createUser( "Jean" );
        try
        {
            AdminUserService.anonymizeUser( user1.getUserId( ), Locale.FRENCH );
            AdminUserService.anonymizeUser( user2.getUserId( ), Locale.FRENCH );
            AdminUser anonymized1 = AdminUserHome.findByPrimaryKey( user1.getUserId( ) );
            AdminUser anonymized2 = AdminUserHome.findByPrimaryKey( user2.getUserId( ) );

            assertEquals( AdminUser.ANONYMIZED_CODE, anonymized1.getStatus( ) );
            assertTrue( anonymized1.getFirstName( ).startsWith( "anonymized_" ), anonymized1.getFirstName( ) );
            assertTrue( anonymized1.getEmail( ).startsWith( "anonymized_" ), anonymized1.getEmail( ) );
            assertTrue( anonymized1.getAccessCode( ).startsWith( "anonymized_" ), anonymized1.getAccessCode( ) );
            assertNotEquals( anonymized1.getFirstName( ), anonymized2.getFirstName( ), "same first name, different values" );
            assertNotEquals( anonymized1.getAccessCode( ), anonymized2.getAccessCode( ) );
        }
        finally
        {
            AdminUserTestUtils.removeUser( user1 );
            AdminUserTestUtils.removeUser( user2 );
            status.forEach( AdminUserHome::updateAnonymizationStatusUserStaticField );
        }
    }
}
