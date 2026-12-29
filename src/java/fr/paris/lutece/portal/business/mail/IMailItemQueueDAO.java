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
package fr.paris.lutece.portal.business.mail;

import java.util.List;

/**
 * This class provides Data Access methods for MailItemQueue objects
 */
public interface IMailItemQueueDAO
{
    /**
     * Insert a new mail item in the table.
     * 
     * @param mailItemQueue
     *            the mail item
     */
    void insert( MailItemQueue mailItemQueue );

    /**
     * return the first mail item in the table
     * 
     * @param nIdMailItemQueue
     *            the id of the mail item
     * @return the first mail item in the table
     */
    MailItemQueue load( int nIdMailItemQueue );

    /**
     * Delete the mail item record in the table
     * 
     * @param nIdMailItemQueue
     *            The indentifier of the mail item to remove
     */
    void delete( int nIdMailItemQueue );

    /**
     *
     * @return the number of mail item present in the core_mail_queue
     */
    int getCountMailItem( );

    /**
     * return the next mail item queue id
     * 
     * @return the next mail item queue id
     */
    int nextMailItemQueueId( );

    /**
     * Lock the mail item, unless it is already locked (taken by another consumer, possibly on another instance)
     * 
     * @param nIdMailItemQueue
     *            the id of the mail item to lock
     * @return true if this call locked the mail item
     */
    boolean lockMailItemQueue( int nIdMailItemQueue );

    /**
     * Gives the mails taken by an instance and still in the table
     *
     * @return the ids of the mails, in order
     */
    List<Integer> selectLockedMails( );
}
