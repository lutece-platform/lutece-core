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
package fr.paris.lutece.portal.service.mail;

import fr.paris.lutece.portal.business.mail.MailItemQueue;
import fr.paris.lutece.portal.business.mail.MailItemQueueHome;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

/**
 * DatabaseQueue
 */
@ApplicationScoped
public class DatabaseQueue implements IMailQueue
{
    /**
     * Put a mail item into the database queue
     * 
     * @param item
     *            The mail item to add to the queue
     */
    @Override
    public void send( MailItem item )
    {
        MailItemQueue mailQueue = new MailItemQueue( );
        mailQueue.setMailItem( item );
        MailItemQueueHome.create( mailQueue );
    }

    /**
     * Get a mail item from the database queue and remove it from the queue
     * 
     * @return The older mail item of the queue
     */
    @Override
    public MailItem consume( )
    {
        MailItemQueue mailItemQueue = MailItemQueueHome.getNextMailItemQueue( );

        // a mail that cannot be read stays locked in the database, where it can still be examined, and does not stop the sending of the next ones
        while ( mailItemQueue != null && mailItemQueue.getMailItem( ) == null )
        {
            mailItemQueue = MailItemQueueHome.getNextMailItemQueue( );
        }

        if ( mailItemQueue == null )
        {
            return null;
        }

        MailItemQueueHome.delete( mailItemQueue.getIdMailItemQueue( ) );

        MailItem item = mailItemQueue.getMailItem( );
        item.setIdInQueue( mailItemQueue.getIdMailItemQueue( ) );

        return item;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> getLockedMails( )
    {
        return MailItemQueueHome.getLockedMails( );
    }

    /**
     * get the DatabaseQueue size
     * 
     * @return the DatabaseQueue size
     */
    @Override
    public int size( )
    {
        return MailItemQueueHome.getMailItemNumber( );
    }
}
