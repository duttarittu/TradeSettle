-- Illustrative seed data for local dev only: ISINs and prices are sample
-- values, not guaranteed to match real-world figures.
INSERT INTO instruments (symbol, name, isin, last_price) VALUES
    ('INFY', 'Infosys Ltd', 'INE009A01021', 1850.00),
    ('TCS', 'Tata Consultancy Services Ltd', 'INE467B01029', 4100.00),
    ('RELIANCE', 'Reliance Industries Ltd', 'INE002A01018', 2950.00),
    ('HDFCBANK', 'HDFC Bank Ltd', 'INE040A01034', 1700.00),
    ('ICICIBANK', 'ICICI Bank Ltd', 'INE090A01021', 1250.00),
    ('SBIN', 'State Bank of India', 'INE062A01020', 820.00),
    ('TATAMOTORS', 'Tata Motors Ltd', 'INE155A01022', 980.00),
    ('WIPRO', 'Wipro Ltd', 'INE075A01022', 550.00),
    ('ITC', 'ITC Ltd', 'INE154A01025', 460.00),
    ('HINDUNILVR', 'Hindustan Unilever Ltd', 'INE030A01027', 2550.00);
