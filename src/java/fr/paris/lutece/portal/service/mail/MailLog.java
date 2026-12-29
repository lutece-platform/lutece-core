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

import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;

/**
 * What the logs and the daemons screen of the back office say of a mail: neither its addresses nor its subject
 */
final class MailLog
{
    private static final Pattern PATTERN_ADDRESS = Pattern.compile( "[^\\s<>\"',;:()]+@[^\\s<>\"',;:()]+" );
    private static final int MAX_CAUSES = 5;

    private MailLog( )
    {
    }

    /**
     * Describes a mail
     *
     * @param mail
     *            the mail
     * @return its id in the queue, when the queue gives one, and its number of recipients
     */
    static String describe( MailItem mail )
    {
        int nRecipients = count( mail.getRecipientsTo( ) ) + count( mail.getRecipientsCc( ) ) + count( mail.getRecipientsBcc( ) );
        return ( mail.getIdInQueue( ) > 0 ? "Mail " + mail.getIdInQueue( ) : "Mail" ) + " - " + nRecipients + " recipient(s)";
    }

    /**
     * Describes a failure: the class and the message of the exception and of its causes, the addresses being masked. The message of an
     * address that cannot be read is not written: it may hold the name of the recipient or an address without its @.
     *
     * @param e
     *            the exception
     * @return the description
     */
    static String describe( Exception e )
    {
        StringBuilder sb = new StringBuilder( );
        Throwable t = e;

        for ( int i = 0; t != null && i < MAX_CAUSES; i++ )
        {
            sb.append( i == 0 ? "" : " / " ).append( t.getClass( ).getSimpleName( ) ).append( " : " ).append( t instanceof AddressException
                    ? "at the position " + ( (AddressException) t ).getPos( ) + " of the address"
                    : PATTERN_ADDRESS.matcher( String.valueOf( t.getMessage( ) ) ).replaceAll( "[address]" ).trim( ) );
            t = t instanceof MessagingException ? ( (MessagingException) t ).getNextException( ) : t.getCause( );
        }

        return sb.toString( );
    }

    private static int count( String strRecipients )
    {
        return StringUtils.isBlank( strRecipients ) ? 0 : MailUtil.getAllStringAdressOfRecipients( strRecipients ).size( );
    }
}
