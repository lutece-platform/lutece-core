package fr.paris.lutece.portal.mocks;

import fr.paris.lutece.portal.service.mail.IMailQueue;
import fr.paris.lutece.portal.service.mail.MailItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@TestAlternative
public class AlternativeMockMailQueue implements IMailQueue
{
    // mails sent during the tests, kept for the assertions; never handed to the sender daemon (consume returns null)
    private static final List<MailItem> SENT_MAILS = Collections.synchronizedList( new ArrayList<>( ) );

    /**
     * @return a copy of the mails sent since the last {@link #clearSentMails()}
     */
    public static List<MailItem> getSentMails( )
    {
        synchronized( SENT_MAILS )
        {
            return new ArrayList<>( SENT_MAILS );
        }
    }

    /**
     * Forget the mails sent so far
     */
    public static void clearSentMails( )
    {
        SENT_MAILS.clear( );
    }


    @Override
    public MailItem consume()
    {
        return null;
    }

    @Override
    public void send(MailItem item)
    {
        SENT_MAILS.add( item );
    }

    @Override
    public int size()
    {
        return 0;
    }

}
