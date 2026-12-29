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
package fr.paris.lutece.util.pool.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The URL of a database is written in the log without what may hold a password
 */
public class ConnectionPoolUrlTest
{
    @Test
    public void testUrlWithoutParametersNorUser( )
    {
        assertEquals( "jdbc:mysql://db:3306/lutece", ConnectionPool.withoutParameters( "jdbc:mysql://db:3306/lutece?user=junit&password=canary" ) );
        // an @ may end a password written before the host: only the type is given
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://db:3306/lutece?user=junit&password=can@ry" ) );
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://junit:12?canary@db/lutece" ) );
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://junit:1234;canary@db/lutece" ) );
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://junit:12/canary?x@db/lutece" ) );
        assertEquals( "jdbc:postgresql://db/lutece", ConnectionPool.withoutParameters( "jdbc:postgresql://db/lutece" ) );
        assertEquals( "jdbc:sqlserver://db:1433", ConnectionPool.withoutParameters( "jdbc:sqlserver://db:1433;password=canary" ) );
    }

    @Test
    public void testOtherFormsGiveTheTypeOnly( )
    {
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://junit:canary@db:3306/lutece" ) );
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://junit:can?ry@db:3306/lutece" ) );
        assertEquals( "jdbc:mysql", ConnectionPool.withoutParameters( "jdbc:mysql://address=(host=db)(password=canary)/lutece" ) );
        assertEquals( "jdbc:oracle", ConnectionPool.withoutParameters( "jdbc:oracle:thin:junit/can@ry@//db:1521/lutece" ) );
        assertEquals( "jdbc:db2", ConnectionPool.withoutParameters( "jdbc:db2://db:50000/x:password=canary;user=junit;" ) );
        assertEquals( "jdbc:hsqldb", ConnectionPool.withoutParameters( "jdbc:hsqldb:mem:lutece;user=junit" ) );
        assertEquals( "", ConnectionPool.withoutParameters( "canary" ) );
        assertEquals( "", ConnectionPool.withoutParameters( null ) );
    }
}
