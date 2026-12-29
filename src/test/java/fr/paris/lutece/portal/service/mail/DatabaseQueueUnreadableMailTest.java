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
package fr.paris.lutece.portal.service.mail;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.mail.MailItemQueueHome;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * A mail of the queue that cannot be read is kept, and the next ones are sent
 */
public class DatabaseQueueUnreadableMailTest extends LuteceTestCase
{
    @Test
    public void testUnreadableMailIsKeptAndTheNextOneIsGiven( )
    {
        DatabaseQueue queue = new DatabaseQueue( );
        while ( queue.consume( ) != null )
        {
            // empty the queue
        }
        List<Integer> listBefore = queue.getLockedMails( );
        MailItem broken = new MailItem( );
        broken.setSubject( "broken" );
        queue.send( broken );
        try ( DAOUtil daoUtil = new DAOUtil( "UPDATE core_mail_item SET mail_item=? WHERE id_mail_queue=( SELECT MAX(id_mail_queue) FROM core_mail_queue )" ) )
        {
            daoUtil.setBytes( 1, new byte [ ] { 1, 2, 3 } );
            daoUtil.executeUpdate( );
        }
        MailItem next = new MailItem( );
        next.setSubject( "next" );
        queue.send( next );

        MailItem given = queue.consume( );
        List<Integer> listLocked = new java.util.ArrayList<>( queue.getLockedMails( ) );
        listLocked.removeAll( listBefore );
        listLocked.forEach( MailItemQueueHome::delete );

        assertNotNull( given );
        assertEquals( "next", given.getSubject( ) );
        assertEquals( 1, listLocked.size( ), "the mail that cannot be read is lost" );
    }
}
